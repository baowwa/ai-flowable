package com.example.aiflowable.sequencing.flowable;

import com.example.aiflowable.sequencing.service.SequencingCaseService;
import org.flowable.engine.delegate.DelegateExecution;
import org.flowable.engine.delegate.JavaDelegate;
import org.springframework.stereotype.Component;

@Component("advanceNodeDelegate")
public class AdvanceNodeDelegate implements JavaDelegate {

    private final SequencingCaseService sequencingCaseService;

    public AdvanceNodeDelegate(SequencingCaseService sequencingCaseService) {
        this.sequencingCaseService = sequencingCaseService;
    }

    @Override
    public void execute(DelegateExecution execution) {
        sequencingCaseService.advanceCase(execution);
    }
}
