package router

import (
	"context"
	"crypto/aes"
	"crypto/cipher"
	"crypto/md5"
	"crypto/sha256"
	"encoding/base64"
	"encoding/hex"
	"encoding/json"
	"errors"
	"fmt"
	"net/http"
	"strconv"
	"strings"
	"time"

	"github.com/ccfos/nightingale/v6/conf"
	"github.com/ccfos/nightingale/v6/models"
	"github.com/gin-gonic/gin"
	"github.com/golang-jwt/jwt"
	"github.com/google/uuid"
	"github.com/toolkits/pkg/ginx"
	"gopkg.in/square/go-jose.v2"
)

type AccessDetails struct {
	AccessUuid   string
	UserIdentity string
}

type Identity struct {
	LoginName  string  `json:"loginname"`
	StaffId    int     `json:"staffid"`
	Expiration string  `json:"expiration"`
	Ticket     *string `json:"ticket"`
}

// 建议可配置, 兼容或明文模式下需要设置为false，最终需要设置为 true
const identitySafeMode = true

type TppUserInfo struct {
	Id    string `json:"id"`    // 用户在HR唯一id
	Ename string `json:"ename"` // 用户英文名
	Cname string `json:"cname"` // 用户中文名
	Email string `json:"email"` // 用户邮箱
}

func DecodeTppToken(token, timestamp, appsecret string) (identity Identity, err error) {
	ciphertext, err := base64.StdEncoding.DecodeString(token)
	if err != nil {
		return
	}
	// 获取密钥32位 MD5 字符串
	h := md5.New()
	if _, err = h.Write([]byte(timestamp + appsecret + timestamp)); err != nil {
		return
	}
	hash := hex.EncodeToString(h.Sum(nil)) // md5(timestamp + appsecret + timestamp)
	key := []byte(hash[0:16])              // 取MD5哈希字符串前16位作为密钥
	iv := []byte(hash[16:])                // 取MD5哈希字符串后16位作为向量值

	// 解密token(算法：aes-128-cbc)
	block, err := aes.NewCipher(key)
	if err != nil {
		return
	}
	blockMode := cipher.NewCBCDecrypter(block, iv) // 指定分组模式，返回一个BlockMode接口对象
	plainText := make([]byte, len(ciphertext))     // 接收明文的byte数组
	blockMode.CryptBlocks(plainText, ciphertext)   // 解密
	plainText = unpadding(plainText)               // 删除填充

	// 解析json字符串到结构体
	var user TppUserInfo
	if err = json.Unmarshal(plainText, &user); err != nil {
		return
	}

	var identityInfo = Identity{
		LoginName: user.Ename,
		//StaffId:   user.Id
	}

	return identityInfo, err
}

// 对密文删除填充
func unpadding(cipherText []byte) []byte {
	if len(cipherText) == 0 {
		return cipherText
	}
	// 取出密文最后一个字节end
	end := cipherText[len(cipherText)-1]
	// 删除填充
	size := len(cipherText) - int(end)
	if size <= 0 || size > len(cipherText) {
		return cipherText
	}
	cipherText = cipherText[:size]
	return cipherText
}

// 获取身份信息
func getIdentity(c *gin.Context) (identity Identity, err error) {
	key := []byte(conf.WoaConf.TOKEN)
	// 1.获取加密身份信息
	identity, err = decodeAuthorizationHeader(c.GetHeader("x-tai-identity"), key)
	// 2.获取加密身份信息失败 尝试获取明文身份信息(兼容模式)
	if err != nil {
		identity, err = getPlainIdentity(c)
	}
	return
}

// decodeAuthorizationHeader 解密函数
func decodeAuthorizationHeader(authorizationHeader string, key []byte) (identity Identity, err error) {
	// 1.将 JWE Compact Serialization 格式的数据解析为 JWE 对象
	encrypted, err := jose.ParseEncrypted(authorizationHeader)
	if err != nil {
		return
	}
	// 2.解密 payload
	decrypted, err := encrypted.Decrypt(key)
	if err != nil {
		return
	}
	// 3.将解密后的数据转换为payload
	if err = json.Unmarshal(decrypted, &identity); err != nil {
		return
	}
	// 4.校验token是否过期
	expTime, err := time.Parse(time.RFC3339, identity.Expiration)
	if err != nil {
		return
	}
	// 检验 token 是否已经过期，增加3分钟缓冲，避免服务器时间差异
	if expTime.Before(time.Now().Add(-3 * time.Minute)) {
		// 演示示例为正常输出结果暂时注释以下err 实际环境需要开启验证
		err = fmt.Errorf("token expire")
		return
	}
	return
}

// 获取明文身份信息
func getPlainIdentity(c *gin.Context) (identity Identity, err error) {
	if c.GetHeader("staffid") == "" || c.GetHeader("staffname") == "" {
		err = errors.New("staffid or staffname is empty")
		return
	}
	staffId, err := strconv.Atoi(c.GetHeader("staffid"))
	if err != nil {
		err = errors.New("invalid staffid")
		return
	}
	staffName := c.GetHeader("staffname")
	identity = Identity{
		LoginName: staffName,
		StaffId:   staffId,
	}
	return
}

// checkSignature 校验签名
func checkSignature(c *gin.Context) (bool, error) {
	var (
		timestampStr = c.GetHeader("timestamp")
		signature    = c.GetHeader("signature")
		extHeaders   = []string{c.GetHeader("x-rio-seq"), "", "", ""}
	)
	if !identitySafeMode {
		extHeaders = []string{c.GetHeader("x-rio-seq"), c.GetHeader("staffid"), c.GetHeader("staffname"), c.GetHeader("x-ext-data")}
	}

	timestamp, err := strconv.Atoi(timestampStr)
	if err != nil {
		return false, fmt.Errorf("invalid timestamp: %s", err)
	}
	if time.Now().Unix()-int64(timestamp) > 180 {
		// demo 为了正常运行，此处异常注释了，实际环境需要开启验证
		return false, errors.New("timestamp expired")
	}

	str := fmt.Sprintf("%s%s%s%s", timestampStr, conf.WoaConf.TOKEN, strings.Join(extHeaders, ","), timestampStr)
	localSignature := fmt.Sprintf("%x", sha256.Sum256([]byte(str)))

	if strings.ToUpper(signature) != strings.ToUpper(localSignature) {
		return false, errors.New("invalid signature")
	}

	return true, nil
}

func (rt *Router) handleTppProxyUser(c *gin.Context) *models.User {

	identity, err := DecodeTppToken(c.GetHeader("x-token"), c.GetHeader("x-timestamp"), conf.TppConf.AppSecret)
	if err != nil {
		ginx.Bomb(http.StatusForbidden, err.Error())
	}
	username := identity.LoginName
	if username == "" {
		ginx.Bomb(http.StatusUnauthorized, "unauthorized")
	}

	user, err := models.UserGetByUsername(rt.Ctx, identity.LoginName)
	if err != nil {
		ginx.Bomb(http.StatusInternalServerError, err.Error())
	}

	if user == nil {
		now := time.Now().Unix()
		user = &models.User{
			Username: identity.LoginName,
			Nickname: identity.LoginName,
			Roles:    strings.Join(rt.HTTP.ProxyAuth.DefaultRoles, " "),
			CreateAt: now,
			UpdateAt: now,
			CreateBy: "system",
			UpdateBy: "system",
		}
		err = user.Add(rt.Ctx)
		if err != nil {
			ginx.Bomb(http.StatusInternalServerError, err.Error())
		}
	}
	return user
}

func (rt *Router) handleProxyUser(c *gin.Context) *models.User {
	verifyResult, errVerify := checkSignature(c)
	if errVerify != nil {
		ginx.Bomb(http.StatusForbidden, errVerify.Error())
	} else if !verifyResult {
		ginx.Bomb(http.StatusForbidden, errVerify.Error())
	}
	userId, getIdErr := getIdentity(c)
	//userNameCookie, err := c.Request.Cookie(rt.HTTP.ProxyAuth.HeaderUserNameKey)
	if getIdErr != nil {
		ginx.Bomb(http.StatusForbidden, getIdErr.Error())
	}
	username := userId.LoginName
	//headerUserNameKey := rt.HTTP.ProxyAuth.HeaderUserNameKey
	//username := c.GetHeader(headerUserNameKey)
	if username == "" {
		ginx.Bomb(http.StatusUnauthorized, "unauthorized")
	}

	user, err := models.UserGetByUsername(rt.Ctx, username)
	if err != nil {
		ginx.Bomb(http.StatusInternalServerError, err.Error())
	}

	if user == nil {
		now := time.Now().Unix()
		user = &models.User{
			Username: username,
			Nickname: username,
			Roles:    strings.Join(rt.HTTP.ProxyAuth.DefaultRoles, " "),
			CreateAt: now,
			UpdateAt: now,
			CreateBy: "system",
			UpdateBy: "system",
		}
		err = user.Add(rt.Ctx)
		if err != nil {
			ginx.Bomb(http.StatusInternalServerError, err.Error())
		}
	}
	return user
}

func (rt *Router) proxyAuth() gin.HandlerFunc {
	return func(c *gin.Context) {
		// Proxy auth
		timestampStr := c.GetHeader("timestamp")
		signature := c.GetHeader("signature")
		if "" != timestampStr && "" != signature {
			user := *rt.handleProxyUser(c)
			c.Set("userid", user.Id)
			c.Set("username", user.Username)
		} else if "" != c.GetHeader("x-timestamp") && "" != c.GetHeader("x-token") {
			// Tpp auth
			timestampStr = c.GetHeader("x-timestamp")
			signature = c.GetHeader("x-token")
			if "" != timestampStr && "" != signature {
				user := *rt.handleTppProxyUser(c)
				c.Set("userid", user.Id)
				c.Set("username", user.Username)
			}
		} else {
			ginx.Bomb(http.StatusUnauthorized, "unauthorized")
		}

		c.Next()
	}
}

func (rt *Router) jwtAuth() gin.HandlerFunc {
	return func(c *gin.Context) {
		metadata, err := rt.extractTokenMetadata(c.Request)
		if err != nil {
			ginx.Bomb(http.StatusUnauthorized, "unauthorized")
		}

		userIdentity, err := rt.fetchAuth(c.Request.Context(), metadata.AccessUuid)
		if err != nil {
			ginx.Bomb(http.StatusUnauthorized, "unauthorized")
		}

		// ${userid}-${username}
		arr := strings.SplitN(userIdentity, "-", 2)
		if len(arr) != 2 {
			ginx.Bomb(http.StatusUnauthorized, "unauthorized")
		}

		userid, err := strconv.ParseInt(arr[0], 10, 64)
		if err != nil {
			ginx.Bomb(http.StatusUnauthorized, "unauthorized")
		}

		c.Set("userid", userid)
		c.Set("username", arr[1])

		c.Next()
	}
}

func (rt *Router) auth() gin.HandlerFunc {
	if rt.HTTP.ProxyAuth.Enable {
		return rt.proxyAuth()
	} else {
		return rt.jwtAuth()
	}
}

func (rt *Router) openAuth() gin.HandlerFunc {
	return func(c *gin.Context) {
		openToken := strings.TrimSpace(c.GetHeader("X-OpenApi-Token"))
		if openToken == "" {
			if authHeader := strings.TrimSpace(c.GetHeader("Authorization")); strings.HasPrefix(authHeader, "Bearer ") {
				openToken = strings.TrimSpace(strings.TrimPrefix(authHeader, "Bearer "))
			}
		}
		if openToken == "" || conf.OpenApiConf.Token == "" || openToken != conf.OpenApiConf.Token {
			ginx.Bomb(http.StatusUnauthorized, "unauthorized")
		}
		// openapi携带用户名(非必须)
		userName := c.GetHeader("openUserName")
		if userName != "" {
			c.Set("user", userName)
		}

		c.Next()
	}
}

// if proxy auth is enabled, mock jwt login/logout/refresh request
func (rt *Router) jwtMock() gin.HandlerFunc {
	return func(c *gin.Context) {
		if !rt.HTTP.ProxyAuth.Enable {
			c.Next()
			return
		}
		if strings.Contains(c.FullPath(), "logout") {
			ginx.Bomb(http.StatusBadRequest, "logout is not supported when proxy auth is enabled")
		}
		user := rt.handleProxyUser(c)
		ginx.NewRender(c).Data(gin.H{
			"user":          user,
			"access_token":  "",
			"refresh_token": "",
		}, nil)
		c.Abort()
	}
}

func (rt *Router) user() gin.HandlerFunc {
	return func(c *gin.Context) {
		userid := c.MustGet("userid").(int64)

		user, err := models.UserGetById(rt.Ctx, userid)
		if err != nil {
			ginx.Bomb(http.StatusUnauthorized, "unauthorized")
		}

		if user == nil {
			ginx.Bomb(http.StatusUnauthorized, "unauthorized")
		}

		c.Set("user", user)
		c.Set("isadmin", user.IsAdmin())
		c.Next()
	}
}

func (rt *Router) userGroupWrite() gin.HandlerFunc {
	return func(c *gin.Context) {
		me := c.MustGet("user").(*models.User)
		ug := UserGroup(rt.Ctx, ginx.UrlParamInt64(c, "id"))

		can, err := me.CanModifyUserGroup(rt.Ctx, ug)
		ginx.Dangerous(err)

		if !can {
			ginx.Bomb(http.StatusForbidden, "forbidden")
		}

		c.Set("user_group", ug)
		c.Next()
	}
}

func (rt *Router) bgro() gin.HandlerFunc {
	return func(c *gin.Context) {
		me := c.MustGet("user").(*models.User)
		bg := BusiGroup(rt.Ctx, ginx.UrlParamInt64(c, "id"))

		if bg != nil {
			can, err := me.CanDoBusiGroup(rt.Ctx, bg)
			ginx.Dangerous(err)

			if !can {
				ginx.Bomb(http.StatusForbidden, "forbidden")
			}
			c.Set("busi_group", bg)
		}
		c.Next()
	}
}

// bgrw 逐步要被干掉，不安全
func (rt *Router) bgrw() gin.HandlerFunc {
	return func(c *gin.Context) {
		me := c.MustGet("user").(*models.User)
		bg := BusiGroup(rt.Ctx, ginx.UrlParamInt64(c, "id"))

		if bg != nil {
			can, err := me.CanDoBusiGroup(rt.Ctx, bg, "rw")
			ginx.Dangerous(err)

			if !can {
				ginx.Bomb(http.StatusForbidden, "forbidden")
			}

			c.Set("busi_group", bg)
		}
		c.Next()
	}
}

// bgrwCheck 要逐渐替换掉bgrw方法，更安全
func (rt *Router) bgrwCheck(c *gin.Context, bgid int64) {
	me := c.MustGet("user").(*models.User)
	bg := BusiGroup(rt.Ctx, bgid)

	if bg != nil {
		can, err := me.CanDoBusiGroup(rt.Ctx, bg, "rw")
		ginx.Dangerous(err)

		if !can {
			ginx.Bomb(http.StatusForbidden, "forbidden")
		}
		c.Set("busi_group", bg)
	}
}

func (rt *Router) bgrwChecks(c *gin.Context, bgids []int64) {
	set := make(map[int64]struct{})

	for i := 0; i < len(bgids); i++ {
		if _, has := set[bgids[i]]; has {
			continue
		}

		rt.bgrwCheck(c, bgids[i])
		set[bgids[i]] = struct{}{}
	}
}

func (rt *Router) bgroCheck(c *gin.Context, bgid int64) {
	me := c.MustGet("user").(*models.User)
	bg := BusiGroup(rt.Ctx, bgid)

	can, err := me.CanDoBusiGroup(rt.Ctx, bg)
	ginx.Dangerous(err)

	if !can {
		ginx.Bomb(http.StatusForbidden, "forbidden")
	}

	c.Set("busi_group", bg)
}

func (rt *Router) perm(operation string) gin.HandlerFunc {
	return func(c *gin.Context) {
		me := c.MustGet("user").(*models.User)

		can, err := me.CheckPerm(rt.Ctx, operation)
		ginx.Dangerous(err)

		if !can {
			ginx.Bomb(http.StatusForbidden, "forbidden")
		}

		c.Next()
	}
}

func (rt *Router) admin() gin.HandlerFunc {
	return func(c *gin.Context) {
		userid := c.MustGet("userid").(int64)

		user, err := models.UserGetById(rt.Ctx, userid)
		if err != nil {
			ginx.Bomb(http.StatusUnauthorized, "unauthorized")
		}

		if user == nil {
			ginx.Bomb(http.StatusUnauthorized, "unauthorized")
		}

		roles := strings.Fields(user.Roles)
		found := false
		for i := 0; i < len(roles); i++ {
			if roles[i] == models.AdminRole {
				found = true
				break
			}
		}

		if !found {
			ginx.Bomb(http.StatusForbidden, "forbidden")
		}

		c.Set("user", user)
		c.Next()
	}
}

func (rt *Router) extractTokenMetadata(r *http.Request) (*AccessDetails, error) {
	token, err := rt.verifyToken(rt.HTTP.JWTAuth.SigningKey, rt.extractToken(r))
	if err != nil {
		return nil, err
	}

	claims, ok := token.Claims.(jwt.MapClaims)
	if ok && token.Valid {
		accessUuid, ok := claims["access_uuid"].(string)
		if !ok {
			return nil, errors.New("failed to parse access_uuid from jwt")
		}

		return &AccessDetails{
			AccessUuid:   accessUuid,
			UserIdentity: claims["user_identity"].(string),
		}, nil
	}

	return nil, err
}

func (rt *Router) extractToken(r *http.Request) string {
	tok := r.Header.Get("Authorization")

	if len(tok) > 6 && strings.ToUpper(tok[0:7]) == "BEARER " {
		return tok[7:]
	}

	return ""
}

func (rt *Router) createAuth(ctx context.Context, userIdentity string, td *TokenDetails) error {
	at := time.Unix(td.AtExpires, 0)
	rte := time.Unix(td.RtExpires, 0)
	now := time.Now()

	errAccess := rt.Redis.Set(ctx, rt.wrapJwtKey(td.AccessUuid), userIdentity, at.Sub(now)).Err()
	if errAccess != nil {
		return errAccess
	}

	errRefresh := rt.Redis.Set(ctx, rt.wrapJwtKey(td.RefreshUuid), userIdentity, rte.Sub(now)).Err()
	if errRefresh != nil {
		return errRefresh
	}

	return nil
}

func (rt *Router) fetchAuth(ctx context.Context, givenUuid string) (string, error) {
	return rt.Redis.Get(ctx, rt.wrapJwtKey(givenUuid)).Result()
}

func (rt *Router) deleteAuth(ctx context.Context, givenUuid string) error {
	return rt.Redis.Del(ctx, rt.wrapJwtKey(givenUuid)).Err()
}

func (rt *Router) deleteTokens(ctx context.Context, authD *AccessDetails) error {
	// get the refresh uuid
	refreshUuid := authD.AccessUuid + "++" + authD.UserIdentity

	// delete access token
	err := rt.Redis.Del(ctx, rt.wrapJwtKey(authD.AccessUuid)).Err()
	if err != nil {
		return err
	}

	// delete refresh token
	err = rt.Redis.Del(ctx, rt.wrapJwtKey(refreshUuid)).Err()
	if err != nil {
		return err
	}

	return nil
}

func (rt *Router) wrapJwtKey(key string) string {
	return rt.HTTP.JWTAuth.RedisKeyPrefix + key
}

type TokenDetails struct {
	AccessToken  string
	RefreshToken string
	AccessUuid   string
	RefreshUuid  string
	AtExpires    int64
	RtExpires    int64
}

func (rt *Router) createTokens(signingKey, userIdentity string) (*TokenDetails, error) {
	td := &TokenDetails{}
	td.AtExpires = time.Now().Add(time.Minute * time.Duration(rt.HTTP.JWTAuth.AccessExpired)).Unix()
	td.AccessUuid = uuid.NewString()

	td.RtExpires = time.Now().Add(time.Minute * time.Duration(rt.HTTP.JWTAuth.RefreshExpired)).Unix()
	td.RefreshUuid = td.AccessUuid + "++" + userIdentity

	var err error
	// Creating Access Token
	atClaims := jwt.MapClaims{}
	atClaims["authorized"] = true
	atClaims["access_uuid"] = td.AccessUuid
	atClaims["user_identity"] = userIdentity
	atClaims["exp"] = td.AtExpires
	at := jwt.NewWithClaims(jwt.SigningMethodHS256, atClaims)
	td.AccessToken, err = at.SignedString([]byte(signingKey))
	if err != nil {
		return nil, err
	}

	// Creating Refresh Token
	rtClaims := jwt.MapClaims{}
	rtClaims["refresh_uuid"] = td.RefreshUuid
	rtClaims["user_identity"] = userIdentity
	rtClaims["exp"] = td.RtExpires
	jrt := jwt.NewWithClaims(jwt.SigningMethodHS256, rtClaims)
	td.RefreshToken, err = jrt.SignedString([]byte(signingKey))
	if err != nil {
		return nil, err
	}

	return td, nil
}

func (rt *Router) verifyToken(signingKey, tokenString string) (*jwt.Token, error) {
	if tokenString == "" {
		return nil, fmt.Errorf("bearer token not found")
	}

	token, err := jwt.Parse(tokenString, func(token *jwt.Token) (interface{}, error) {
		if _, ok := token.Method.(*jwt.SigningMethodHMAC); !ok {
			return nil, fmt.Errorf("unexpected jwt signing method: %v", token.Header["alg"])
		}
		return []byte(signingKey), nil
	})
	if err != nil {
		return nil, err
	}
	return token, nil
}
