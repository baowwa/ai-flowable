package com.example.aiflowable.sequencing.flowable;

import com.example.aiflowable.sequencing.service.SequencingCaseService;
import org.flowable.task.service.delegate.DelegateTask;
import org.flowable.task.service.delegate.TaskListener;
import org.springframework.stereotype.Component;

@Component("nodeTaskCreateListener")
public class NodeTaskCreateListener implements TaskListener {

    private final SequencingCaseService sequencingCaseService;

    public NodeTaskCreateListener(SequencingCaseService sequencingCaseService) {
        this.sequencingCaseService = sequencingCaseService;
    }

    @Override
    public void notify(DelegateTask delegateTask) {
        sequencingCaseService.onNodeTaskCreated(delegateTask);
    }
}
