package microstamp.step2.service;

import microstamp.step2.entity.ControlStructureLayout;

import java.util.UUID;

public interface ControlStructureLayoutService {

    ControlStructureLayout findByAnalysisId (UUID analysisId);
}
