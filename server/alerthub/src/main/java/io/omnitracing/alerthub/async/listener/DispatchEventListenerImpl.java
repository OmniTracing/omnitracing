package io.omnitracing.alerthub.async.listener;

import io.omnitracing.alerthub.Constants;
import io.omnitracing.alerthub.async.EventListener;
import io.omnitracing.alerthub.async.event.Event;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Service;

/**
 * @create 2023/12/22 14:25
 */
@Service
@Order(Constants.NOTIFY_HANDLER_ORDER)
public class DispatchEventListenerImpl implements EventListener {

    public void onEvent(Event event) {
//        if (event == null || EventTypeEnum.DISPATCH != event.getType()) {
//            return;
//        }
//        if (event.getAlertEvent() != null) {
//            event.getAlertEvent().getReceivers();
//            // TODO 通知
//            Event.OperateLog operateLog = new Event.OperateLog()
//                    .setOperator("SYSTEM")
//                    .setOperateType(OperateAuditTypeEnum.DISPATCH.getCode())
//                    .setCreateAt(new Date())
//                    .setDetail("人员分派");
//            event.setOperateLog(operateLog);
//        }
    }
}
