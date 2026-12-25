package io.omnitracing.alerthub.web;

public class UserSession {
    private String userId;
    private String accessKeyId;
//    private RequestSigner signer;

    public UserSession(String userId) {
        this.userId = userId;
    }

    public UserSession(String userId, String accessKeyId, String accessKeySecret) {
        this.userId = userId;
        this.accessKeyId = accessKeyId;
        //this.signer = new BasicAuthRequestSigner("HMacSHA1", accessKeySecret);
    }

    public String getUserId() {
        return userId;
    }

    public String getAccessKeyId() {
        return accessKeyId;
    }

//    public RequestSigner getSigner() {
//        return signer;
//    }
}
