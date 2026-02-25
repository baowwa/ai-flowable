package com.example.aiflowable.sequencing.flowable;

import com.example.aiflowable.sequencing.service.SequencingCaseService;
import org.flowable.engine.delegate.DelegateExecution;
import org.flowable.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

@Component("initSequencingCaseDelegate")
public class InitSequencingCaseDelegate implements JavaDelegate {

    private final SequencingCaseService sequencingCaseService;

    public InitSequencingCaseDelegate(SequencingCaseService sequencingCaseService) {
        this.sequencingCaseService = sequencingCaseService;
    }

    @Override
    public void execute(DelegateExecution execution) {
        sequencingCaseService.initializeCase(execution);
    }
}
