package io.omnitracing.alerthub.web;

import io.omnitracing.alerthub.model.BaseResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.UUID;
import java.util.function.Function;

public class ApiRequestSession {
    private static final Logger LOGGER = LoggerFactory.getLogger(ApiRequestSession.class);

    private String host;
    private String requestId;
    private UserSession userSession;

    public ApiRequestSession() {
        this.requestId = UUID.randomUUID().toString().toUpperCase();
    }

    //public static UserSession validateUser(String userId) throws BizException {
    //    ApiRequestSession session = CURRENT.get();
    //    if (userId != null) {
    //        if (!userId.equals(session.userSession.getUserId())) {
    //            LOGGER.error("{},{},{}",userId, session.getUserSession().getUserId(), session.getUserSession().getAccessKeyId());
    //            throw new BizException(ErrorCode.INVALID_USER);
    //        }
    //    }
    //    return session.userSession;
    //}

    public static <E extends BaseResponse> E createBaseResponse() {
        return createResponse(requestId -> (E) new BaseResponse());
    }

    public static <E extends BaseResponse> E createResponse(Function<String, E> func) {
        try {
            String requestId = UUID.randomUUID().toString().toUpperCase();
            E result = func.apply(requestId);
            result.setRequestId(requestId);
            return result;
        } catch (Exception ex) {
            LOGGER.error("createResponse Failed:", ex);
            throw new RuntimeException(ex);
        }
    }

    public String getRequestId() {
        return this.requestId;
    }

    public UserSession getUserSession() {
        return userSession;
    }

    void setUserSession(UserSession userSession) {
        this.userSession = userSession;
    }
}
