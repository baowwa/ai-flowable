package com.example.aiflowable.flowable.delegate;

import org.flowable.engine.delegate.DelegateExecution;
import org.flowable.engine.delegate.JavaDelegate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class LeaveApprovedNotificationDelegate implements JavaDelegate {

    private static final Logger log = LoggerFactory.getLogger(LeaveApprovedNotificationDelegate.class);

    @Override
    public void execute(DelegateExecution execution) {
        // 从流程上下文读取业务变量
        String employee = (String) execution.getVariable("employee");
        Integer days = (Integer) execution.getVariable("days");

        // 模拟发送通知并写入审计变量
        log.info("Leave approved notification executed. employee={}, days={}", employee, days);
        execution.setVariable("approvalNotification", "SENT");
    }
}
