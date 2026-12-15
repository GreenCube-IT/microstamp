package microstamp.step2.service;

import microstamp.step2.dto.layout.LayoutDocumentDto;

import java.util.UUID;

public interface ControlStructureLayoutService {

    LayoutDocumentDto findByAnalysisId (UUID analysisId);

    void insert (UUID analysisId, LayoutDocumentDto insertDto);
}
