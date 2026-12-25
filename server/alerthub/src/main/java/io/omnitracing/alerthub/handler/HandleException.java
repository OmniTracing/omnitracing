package io.omnitracing.alerthub.handler;


public class HandleException extends RuntimeException {

    public HandleException(Exception ex) {
        super(ex.getMessage(), ex);
    }

    public HandleException(String message) {
        super(message);
    }

    public HandleException(String message, Exception ex) {
        super(message, ex);
    }

    @Override
    public String toString() {
        return "BizException <" + "> " + this.getMessage();
    }

}
