package microstamp.step2.service.impl;

import microstamp.step2.entity.ControlStructureLayout;
import microstamp.step2.repository.ControlStructureLayoutRepository;
import microstamp.step2.service.ControlStructureLayoutService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class ControlStructureLayoutServiceImpl implements ControlStructureLayoutService {

    @Autowired
    private ControlStructureLayoutRepository controlStructureLayoutRepository;

    public ControlStructureLayout findByAnalysisId (UUID analysisId) {
        return controlStructureLayoutRepository.findByAnalysisId(analysisId);
    }
}
