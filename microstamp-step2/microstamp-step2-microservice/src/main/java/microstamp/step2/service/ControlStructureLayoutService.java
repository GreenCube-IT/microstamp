package microstamp.step2.service;

import microstamp.step2.dto.layout.LayoutDocumentReadDto;

import java.util.UUID;

public interface ControlStructureLayoutService {

    LayoutDocumentReadDto findByAnalysisId (UUID analysisId);

    void insert (UUID analysisId, LayoutDocumentReadDto insertDto);
}
