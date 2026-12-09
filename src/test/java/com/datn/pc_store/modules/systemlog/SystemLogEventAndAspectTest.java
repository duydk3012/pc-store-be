package com.datn.pc_store.modules.systemlog;

import com.datn.pc_store.modules.mining.controller.AdminMiningController;
import com.datn.pc_store.modules.mining.dto.MiningRunRequest;
import com.datn.pc_store.modules.mining.dto.MiningRunResponse;
import com.datn.pc_store.modules.mining.enums.MiningModelType;
import com.datn.pc_store.modules.systemlog.annotation.LogActivity;
import com.datn.pc_store.modules.systemlog.annotation.SystemLogAspect;
import com.datn.pc_store.modules.systemlog.dto.SystemLogCreateCommand;
import com.datn.pc_store.modules.systemlog.enums.SystemLogAction;
import com.datn.pc_store.modules.systemlog.enums.SystemLogModule;
import com.datn.pc_store.modules.systemlog.enums.SystemLogStatus;
import com.datn.pc_store.modules.systemlog.event.SystemLogEvent;
import com.datn.pc_store.modules.systemlog.event.SystemLogEventListener;
import com.datn.pc_store.modules.systemlog.event.SystemLogPublisher;
import com.datn.pc_store.modules.systemlog.service.SystemLogService;
import org.aopalliance.intercept.MethodInvocation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.lang.reflect.AccessibleObject;
import java.lang.reflect.Method;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SystemLogEventAndAspectTest {

    @Mock
    private SystemLogService systemLogService;

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    @Test
    @DisplayName("SystemLogEventListener có @TransactionalEventListener(AFTER_COMMIT, fallbackExecution=true) cho SUCCESS và @EventListener cho FAILED")
    void testEventListenerAnnotationsAndDelegation() throws NoSuchMethodException {
        Method successMethod = SystemLogEventListener.class.getMethod("onSuccessOrGeneralEvent", SystemLogEvent.class);
        TransactionalEventListener txListener = successMethod.getAnnotation(TransactionalEventListener.class);
        assertNotNull(txListener);
        assertEquals(TransactionPhase.AFTER_COMMIT, txListener.phase());
        assertTrue(txListener.fallbackExecution());

        Method failedMethod = SystemLogEventListener.class.getMethod("onFailedEvent", SystemLogEvent.class);
        EventListener failedListener = failedMethod.getAnnotation(EventListener.class);
        assertNotNull(failedListener);

        SystemLogEventListener listener = new SystemLogEventListener(systemLogService);
        SystemLogCreateCommand successCmd = SystemLogCreateCommand.builder()
                .module(SystemLogModule.ORDER)
                .action(SystemLogAction.CREATE)
                .status(SystemLogStatus.SUCCESS)
                .description("Tạo đơn thành công")
                .build();
        SystemLogCreateCommand failedCmd = SystemLogCreateCommand.builder()
                .module(SystemLogModule.AUTH)
                .action(SystemLogAction.LOGIN)
                .status(SystemLogStatus.FAILED)
                .description("Đăng nhập thất bại")
                .build();

        listener.onSuccessOrGeneralEvent(new SystemLogEvent(this, successCmd));
        listener.onFailedEvent(new SystemLogEvent(this, failedCmd));

        verify(systemLogService).saveLog(successCmd);
        verify(systemLogService).saveLog(failedCmd);
    }

    @Test
    @DisplayName("SystemLogAspect bóc ResponseEntity.getBody() để lấy resourceId và resourceCode từ @LogActivity")
    void testSystemLogAspectUnwrapsResponseEntity() throws Throwable {
        SystemLogPublisher publisher = new SystemLogPublisher(applicationEventPublisher);
        @SuppressWarnings("unchecked")
        ObjectProvider<SystemLogPublisher> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(publisher);

        SystemLogAspect aspect = new SystemLogAspect(provider);
        Method targetMethod = SampleController.class.getMethod("exportSample");
        ResponseEntity<SampleDto> responseEntity = ResponseEntity.ok(new SampleDto(555L, "TAX-2026"));

        MethodInvocation invocation = new MethodInvocation() {
            @Override
            public Object[] getArguments() {
                return new Object[0];
            }

            @Override
            public Object proceed() {
                return responseEntity;
            }

            @Override
            public Object getThis() {
                return new SampleController();
            }

            @Override
            public AccessibleObject getStaticPart() {
                return targetMethod;
            }

            @Override
            public Method getMethod() {
                return targetMethod;
            }
        };

        Object ret = aspect.invoke(invocation);
        assertSame(responseEntity, ret);

        ArgumentCaptor<SystemLogEvent> eventCaptor = ArgumentCaptor.forClass(SystemLogEvent.class);
        verify(applicationEventPublisher).publishEvent(eventCaptor.capture());

        SystemLogCreateCommand published = eventCaptor.getValue().getCommand();
        assertEquals(SystemLogModule.SYSTEM, published.getModule());
        assertEquals(SystemLogAction.EXPORT, published.getAction());
        assertEquals("TAX_REPORT", published.getResourceType());
        assertEquals(555L, published.getResourceId());
        assertEquals("TAX-2026", published.getResourceCode());
        assertTrue(published.getDescription().contains("TAX-2026"));
    }

    @Test
    @DisplayName("AdminMiningController.runMining & activateRun gắn @LogActivity chuẩn module SYSTEM / MINING_MODEL_RUN")
    void adminMiningControllerMethodsHaveLogActivityAndPublishAuditEvents() throws Throwable {
        Method runMethod = AdminMiningController.class.getMethod("runMining", MiningRunRequest.class);
        LogActivity runLog = runMethod.getAnnotation(LogActivity.class);
        assertNotNull(runLog);
        assertEquals(SystemLogModule.SYSTEM, runLog.module());
        assertEquals(SystemLogAction.CREATE, runLog.action());
        assertEquals("MINING_MODEL_RUN", runLog.resourceType());

        Method activateMethod = AdminMiningController.class.getMethod("activateRun", Long.class);
        LogActivity activateLog = activateMethod.getAnnotation(LogActivity.class);
        assertNotNull(activateLog);
        assertEquals(SystemLogModule.SYSTEM, activateLog.module());
        assertEquals(SystemLogAction.UPDATE, activateLog.action());
        assertEquals("MINING_MODEL_RUN", activateLog.resourceType());

        SystemLogPublisher publisher = new SystemLogPublisher(applicationEventPublisher);
        @SuppressWarnings("unchecked")
        ObjectProvider<SystemLogPublisher> provider = mock(ObjectProvider.class);
        when(provider.getIfAvailable()).thenReturn(publisher);
        SystemLogAspect aspect = new SystemLogAspect(provider);

        ResponseEntity<MiningRunResponse> runResponse = ResponseEntity.ok(
                MiningRunResponse.builder().id(88L).modelType(MiningModelType.PRODUCT_CLUSTERING).build()
        );
        aspect.invoke(new MethodInvocation() {
            @Override public Object[] getArguments() { return new Object[]{new MiningRunRequest()}; }
            @Override public Object proceed() { return runResponse; }
            @Override public Object getThis() { return new Object(); }
            @Override public AccessibleObject getStaticPart() { return runMethod; }
            @Override public Method getMethod() { return runMethod; }
        });

        ArgumentCaptor<SystemLogEvent> captor = ArgumentCaptor.forClass(SystemLogEvent.class);
        verify(applicationEventPublisher).publishEvent(captor.capture());
        assertEquals(88L, captor.getValue().getCommand().getResourceId());
        assertEquals("MINING_MODEL_RUN", captor.getValue().getCommand().getResourceType());
    }

    public static class SampleController {
        @LogActivity(
                module = SystemLogModule.SYSTEM,
                action = SystemLogAction.EXPORT,
                resourceType = "TAX_REPORT",
                description = "Xuất báo cáo"
        )
        public ResponseEntity<SampleDto> exportSample() {
            return ResponseEntity.ok(new SampleDto(1L, "CODE"));
        }
    }

    public record SampleDto(Long id, String code) {
        public Long getId() {
            return id;
        }

        public String getCode() {
            return code;
        }
    }
}
