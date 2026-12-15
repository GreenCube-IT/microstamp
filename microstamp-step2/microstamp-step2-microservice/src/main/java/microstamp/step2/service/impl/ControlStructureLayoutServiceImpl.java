package microstamp.step2.service.impl;

import microstamp.step2.dto.layout.LayoutDocumentDto;
import microstamp.step2.entity.ControlStructureLayout;
import microstamp.step2.mapper.ControlStructureLayoutMapper;
import microstamp.step2.repository.ControlStructureLayoutRepository;
import microstamp.step2.service.ControlStructureLayoutService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class ControlStructureLayoutServiceImpl implements ControlStructureLayoutService {

    @Autowired
    private ControlStructureLayoutRepository controlStructureLayoutRepository;

    public LayoutDocumentDto findByAnalysisId (UUID analysisId) {
        ControlStructureLayout layout = controlStructureLayoutRepository.findByAnalysisId(analysisId);
        LayoutDocumentDto dto = null;

        if (layout != null && layout.getLayoutDocument() != null) {
           dto = ControlStructureLayoutMapper.toLayoutDto(layout.getLayoutDocument());
        }

        return dto;
    }

    public void insert (UUID analysisId, LayoutDocumentDto insertDto) {
        ControlStructureLayout entity = controlStructureLayoutRepository.findByAnalysisId(analysisId);

        if (entity == null)
            entity = new ControlStructureLayout();

        entity.setAnalysisId(analysisId);
        entity.setLayoutDocument(ControlStructureLayoutMapper.toDocument(insertDto));

        controlStructureLayoutRepository.save(entity);
    }

}
