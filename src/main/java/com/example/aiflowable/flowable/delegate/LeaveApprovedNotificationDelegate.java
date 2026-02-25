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
        String employee = (String) execution.getVariable("employee");
        Integer days = (Integer) execution.getVariable("days");

        log.info("Leave approved notification executed. employee={}, days={}", employee, days);
        execution.setVariable("approvalNotification", "SENT");
    }
}
