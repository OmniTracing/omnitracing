package io.omnitracing.alerthub.async.listener;

import io.omnitracing.alerthub.Constants;
import io.omnitracing.alerthub.anno.EventBusListenerAnno;
import io.omnitracing.alerthub.async.EventListener;
import io.omnitracing.alerthub.async.event.Event;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Service;

/**
 * @create 2023/12/22 11:22
 */
@Service
@Order(Constants.NOTIFY_HANDLER_ORDER)
public class NotifyEventListenerImpl implements EventListener {

    @EventBusListenerAnno(order = 20)
    public void onEvent(Event event) {
//        if (event == null || EventTypeEnum.NOTIFY != event.getType()) {
//            return;
//        }
//        if (event.getAlertEvent() != null) {
//            event.getAlertEvent().getReceivers();
//            // TODO 通知
//            Event.OperateLog operateLog = new Event.OperateLog()
//                    .setOperator("SYSTEM")
//                    .setOperateType(OperateAuditTypeEnum.NOTIFY.getCode())
//                    .setCreateAt(new Date())
//                    .setDetail("发送消息");
//            event.setOperateLog(operateLog);
//        }
    }
}
