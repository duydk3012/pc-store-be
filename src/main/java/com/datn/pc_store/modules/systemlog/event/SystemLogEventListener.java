package com.datn.pc_store.modules.systemlog.event;

import com.datn.pc_store.modules.systemlog.service.SystemLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class SystemLogEventListener {

    private final SystemLogService systemLogService;

    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT,
            fallbackExecution = true,
            condition = "#event.command != null && #event.command.status != T(com.datn.pc_store.modules.systemlog.enums.SystemLogStatus).FAILED"
    )
    public void onSuccessOrGeneralEvent(SystemLogEvent event) {
        if (event == null || event.getCommand() == null) {
            return;
        }
        systemLogService.saveLog(event.getCommand());
    }

    @EventListener(
            condition = "#event.command != null && #event.command.status == T(com.datn.pc_store.modules.systemlog.enums.SystemLogStatus).FAILED"
    )
    public void onFailedEvent(SystemLogEvent event) {
        if (event == null || event.getCommand() == null) {
            return;
        }
        systemLogService.saveLog(event.getCommand());
    }
}
