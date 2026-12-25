package io.omnitracing.alerthub.handler;


public abstract class AbstractAlertHandler implements AlertHandler {

    protected AlertHandler next;

    AbstractAlertHandler(AlertHandler next) {
        this.next = next;
    }

    protected boolean hasNext() {
        return next != null;
    }

    protected AlertHandler getNext() {
        return next;
    }

    @Override
    public void setNext(AlertHandler next) {
        this.next = next;
    }
}
