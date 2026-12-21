package microstamp.step2.service.impl;

import microstamp.step2.client.MicroStampAuthClient;
import microstamp.step2.dto.component.ComponentReadDto;
import microstamp.step2.dto.connection.ConnectionReadDto;
import microstamp.step2.dto.controlstructure.ControlStructureInsertDto;
import microstamp.step2.dto.controlstructure.ControlStructureReadDto;
import microstamp.step2.dto.interaction.InteractionReadDto;
import microstamp.step2.dto.layout.LayoutDocumentReadDto;
import microstamp.step2.layout.ControlStructureLayoutDocument;
import microstamp.step2.mapper.ControlStructureLayoutMapper;
import microstamp.step2.service.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Component
public class ControlStructureServiceImpl implements ControlStructureService {

    private final ControlStructureLayoutResolver layoutResolver =
            new ControlStructureLayoutResolver();

    @Autowired
    private ComponentService componentService;

    @Autowired
    private ConnectionService connectionService;

    @Autowired
    private InteractionService interactionService;

    @Autowired
    private MicroStampAuthClient microStampAuthClient;

    @Autowired
    private EnvironmentService environmentService;

    @Autowired
    private ControlStructureLayoutService controlStructureLayoutService;

    @Override
    @Transactional
    public ControlStructureReadDto saveControlStructure(ControlStructureInsertDto dto) {
        UUID analysisId = dto.getAnalysisId();
        microStampAuthClient.getAnalysisById(analysisId);

        if (dto.getLayout() != null) {
            layoutResolver.validateForWrite(dto.getLayout());
        }

        DatabaseDomainElements dbElements = getDbElements(analysisId);

        ControlStructureContext context = new ControlStructureContext(
                dto, dbElements);

        ComponentStructureSync componentSync = new ComponentStructureSync(componentService);
        EnvironmentStructureSync environmentSync = new EnvironmentStructureSync(environmentService);
        ConnectionStructureSync connectionSync = new ConnectionStructureSync(connectionService);
        InteractionStructureSync interactionSync = new InteractionStructureSync(interactionService);

        componentSync.putPayloadExistingComponentsInCodeToIdMap(context);
        environmentSync.synchronizeEnvironment(context);
        componentSync.saveNewComponents(context);
        componentSync.updateExistingComponents(context);

        connectionSync.createConnectionCodeToIdMap(context);
        connectionSync.saveConnections(context);
        connectionSync.updateExistingConnections(context);

        interactionSync.saveInteractions(context);

        interactionSync.cleanUpRemoved(context);
        connectionSync.cleanUpRemoved(context);
        componentSync.cleanUpRemoved(context);
        environmentSync.cleanUpRemoved(context);

        DatabaseDomainElements synchronizedElements = getDbElements(analysisId);
        if (dto.getLayout() != null) {
            LayoutDocumentReadDto resolvedLayout = layoutResolver.resolveForWrite(
                    dto.getLayout(), context, synchronizedElements);
            controlStructureLayoutService.save(analysisId, resolvedLayout);
        }

        LayoutDocumentReadDto dbLayoutDocument = controlStructureLayoutService.findByAnalysisId(analysisId);
        LayoutDocumentReadDto validDocumentDto = null;
        if (dbLayoutDocument != null) {
            ControlStructureLayoutDocument validDocument =
                    layoutResolver.filterForRead(synchronizedElements, dbLayoutDocument);
            validDocumentDto = ControlStructureLayoutMapper.toLayoutDto(validDocument);
        }

        return buildReadDto(
                analysisId,
                synchronizedElements.getDbComponents(),
                synchronizedElements.getDbConnections(),
                validDocumentDto);
    }

    @Override
    @Transactional(readOnly = true)
    public ControlStructureReadDto findByAnalysisId(UUID analysisId) {
        microStampAuthClient.getAnalysisById(analysisId);

        DatabaseDomainElements dbElements = getDbElements(analysisId);
        LayoutDocumentReadDto dbLayoutDocument = controlStructureLayoutService.findByAnalysisId(analysisId);

        if(dbLayoutDocument == null)
            return buildReadDto(analysisId, dbElements.getDbComponents(), dbElements.getDbConnections(), null);

        ControlStructureLayoutDocument validDocument =
                layoutResolver.filterForRead(dbElements, dbLayoutDocument);
        LayoutDocumentReadDto validDocumentDto = ControlStructureLayoutMapper.toLayoutDto(validDocument);

        return buildReadDto(analysisId, dbElements.getDbComponents(), dbElements.getDbConnections(), validDocumentDto);
    }

    private DatabaseDomainElements getDbElements(UUID analysisId) {
        List<ComponentReadDto> dbComponents = componentService.findByAnalysisId(analysisId);
        List<ConnectionReadDto> dbConnections = connectionService.findByAnalysisId(analysisId);
        List<InteractionReadDto> dbInteractions = interactionService.findByAnalysisId(analysisId);

        return DatabaseDomainElements.builder()
                .dbComponents(dbComponents)
                .dbConnections(dbConnections)
                .dbInteractions(dbInteractions)
                .build();
    }

    private ControlStructureReadDto buildReadDto(
            UUID analysisId,
            List<ComponentReadDto> components,
            List<ConnectionReadDto> connections,
            LayoutDocumentReadDto layout){

        return ControlStructureReadDto.builder()
                .analysisId(analysisId)
                .components(components)
                .connections(connections)
                .layout(layout)
                .build();
    }
}