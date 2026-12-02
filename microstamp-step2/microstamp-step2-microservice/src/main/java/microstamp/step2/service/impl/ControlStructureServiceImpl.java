package microstamp.step2.service.impl;

import microstamp.step2.client.MicroStampAuthClient;
import microstamp.step2.dto.component.ComponentReadDto;
import microstamp.step2.dto.connection.ConnectionReadDto;
import microstamp.step2.dto.controlstructure.ControlStructureInsertDto;
import microstamp.step2.dto.controlstructure.ControlStructureReadDto;
import microstamp.step2.dto.interaction.InteractionReadDto;
import microstamp.step2.service.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Component
public class ControlStructureServiceImpl implements ControlStructureService {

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

    @Override
    @Transactional
    public ControlStructureReadDto saveControlStructure(ControlStructureInsertDto dto) {
        UUID analysisId = dto.getAnalysisId();
        microStampAuthClient.getAnalysisById(analysisId);

        List<ComponentReadDto> dbComponents = componentService.findByAnalysisId(analysisId);
        List<ConnectionReadDto> dbConnections = connectionService.findByAnalysisId(analysisId);
        List<InteractionReadDto> dbInteractions = interactionService.findByAnalysisId(analysisId);

        ControlStructureContext context = new ControlStructureContext(
                dto, dbComponents, dbConnections, dbInteractions);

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

        return buildReadDto(analysisId);
    }

    @Override
    @Transactional(readOnly = true)
    public ControlStructureReadDto findByAnalysisId(UUID analysisId) {
        microStampAuthClient.getAnalysisById(analysisId);

        return buildReadDto(analysisId);
   }

    private ControlStructureReadDto buildReadDto(UUID analysisId){

        return ControlStructureReadDto.builder()
                .analysisId(analysisId)
                .components(componentService.findByAnalysisId(analysisId))
                .connections(connectionService.findByAnalysisId(analysisId))
                .build();
    }
}