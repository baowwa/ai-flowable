package com.example.aiflowable.flowable.listener;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.flowable.task.service.delegate.DelegateTask;
import org.flowable.task.service.delegate.TaskListener;

import java.time.Instant;

@Component
public class ManagerApprovalTaskAuditListener implements TaskListener {

    private static final Logger log = LoggerFactory.getLogger(ManagerApprovalTaskAuditListener.class);

    @Override
    public void notify(DelegateTask delegateTask) {
        String eventName = delegateTask.getEventName();
        log.info(
            "ManagerApprovalTask event={} taskId={} assignee={} processInstanceId={}",
            eventName,
            delegateTask.getId(),
            delegateTask.getAssignee(),
            delegateTask.getProcessInstanceId()
        );

        if ("create".equals(eventName)) {
            delegateTask.setVariable("managerApprovalTaskCreated", true);
            delegateTask.setVariable("managerApprovalTaskCreatedAt", Instant.now().toString());
        } else if ("complete".equals(eventName)) {
            delegateTask.setVariable("managerApprovalTaskCompleted", true);
            delegateTask.setVariable("managerApprovalTaskCompletedAt", Instant.now().toString());
        }
    }
}
