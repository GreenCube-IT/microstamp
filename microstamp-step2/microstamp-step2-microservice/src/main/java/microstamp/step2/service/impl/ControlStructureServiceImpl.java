package microstamp.step2.service.impl;

import microstamp.step2.client.MicroStampAuthClient;
import microstamp.step2.dto.component.ComponentReadDto;
import microstamp.step2.dto.connection.ConnectionReadDto;
import microstamp.step2.dto.controlstructure.ControlStructureInsertDto;
import microstamp.step2.dto.controlstructure.ControlStructureReadDto;
import microstamp.step2.dto.interaction.InteractionReadDto;
import microstamp.step2.dto.layout.LayoutDto;
import microstamp.step2.entity.ControlStructureLayout;
import microstamp.step2.layout.ComponentLayout;
import microstamp.step2.layout.ConnectionLayout;
import microstamp.step2.layout.ControlStructureLayoutDocument;
import microstamp.step2.layout.InteractionLayout;
import microstamp.step2.service.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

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

    @Autowired
    private ControlStructureLayoutService controlStructureLayoutService;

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

        return buildReadDto(
                analysisId,
                componentService.findByAnalysisId(analysisId),
                connectionService.findByAnalysisId(analysisId),
                null);
    }

    @Override
    @Transactional(readOnly = true)
    public ControlStructureReadDto findByAnalysisId(UUID analysisId) {
        microStampAuthClient.getAnalysisById(analysisId);

        List<ComponentReadDto> dbComponents = componentService.findByAnalysisId(analysisId);
        List<ConnectionReadDto> dbConnections = connectionService.findByAnalysisId(analysisId);
        List<InteractionReadDto> dbInteractions = interactionService.findByAnalysisId(analysisId);

        ControlStructureLayout layout = controlStructureLayoutService.findByAnalysisId(analysisId);

        if(layout == null || layout.getLayoutDocument() == null)
            return buildReadDto(analysisId, dbComponents, dbConnections, null);

        ControlStructureLayoutDocument document = layout.getLayoutDocument();
        List<ComponentLayout> componentLayouts = new ArrayList<>(
                document.getComponentLayouts() == null
                        ? Collections.emptyList()
                        : document.getComponentLayouts());
        List<ConnectionLayout> connectionLayouts = new ArrayList<>(
                document.getConnectionLayouts() == null
                        ? Collections.emptyList()
                        : document.getConnectionLayouts());
        List<InteractionLayout> interactionLayouts = new ArrayList<>(
                document.getInteractionLayouts() == null
                        ? Collections.emptyList()
                        : document.getInteractionLayouts());

        LayoutDto layoutDto = LayoutDto.builder()
                .schemaVersion(document.getSchemaVersion())
                .componentLayouts(componentLayouts)
                .connectionLayouts(connectionLayouts)
                .interactionLayouts(interactionLayouts)
                .build();

        layoutDto.setComponentLayouts(getValidComponentLayouts(dbComponents, componentLayouts));
        layoutDto.setConnectionLayouts(getValidConnectionLayouts(dbConnections, connectionLayouts));
        layoutDto.setInteractionLayouts(getValidInteractionLayouts(dbInteractions, interactionLayouts));

        return buildReadDto(analysisId, dbComponents, dbConnections, layoutDto);
    }

    private List<ComponentLayout> getValidComponentLayouts (
            List<ComponentReadDto> dbComponents,
            List<ComponentLayout> componentLayouts) {

        Set<UUID> dbComponentsSet = new HashSet<>();
        List<ComponentLayout> validLayouts = new LinkedList<>();

        if (!dbComponents.isEmpty()) {
            for (ComponentReadDto dbComponent : dbComponents) {
                dbComponentsSet.add(dbComponent.getId());
            }
        }

        for (ComponentLayout componentLayout : componentLayouts) {
            if (dbComponentsSet.contains(componentLayout.getComponentId()))
                validLayouts.add(componentLayout);
        }

        return validLayouts;
    }

    private List<ConnectionLayout> getValidConnectionLayouts (
            List<ConnectionReadDto> dbConnections,
            List<ConnectionLayout> connectionLayouts) {

        Set<UUID> dbConnectionsSet = new HashSet<>();
        List<ConnectionLayout> validLayouts = new LinkedList<>();

        if(!dbConnections.isEmpty())
            for (ConnectionReadDto dbConnection : dbConnections)
                dbConnectionsSet.add(dbConnection.getId());

        for (ConnectionLayout connectionLayout : connectionLayouts)
            if(dbConnectionsSet.contains(connectionLayout.getConnectionId()))
                validLayouts.add(connectionLayout);

        return validLayouts;
    }

    private List<InteractionLayout> getValidInteractionLayouts (
            List<InteractionReadDto> dbInteractions,
            List<InteractionLayout> interactionLayouts){

        Set<UUID> dbInteractionsSet = new HashSet<>();
        List<InteractionLayout> validLayouts = new LinkedList<>();

        if(!dbInteractions.isEmpty())
            for (InteractionReadDto dbInteraction : dbInteractions)
                dbInteractionsSet.add(dbInteraction.getId());

        for (InteractionLayout interactionLayout : interactionLayouts)
            if(dbInteractionsSet.contains(interactionLayout.getInteractionId()))
                validLayouts.add(interactionLayout);

        return validLayouts;
    }

    private ControlStructureReadDto buildReadDto(
            UUID analysisId,
            List<ComponentReadDto> components,
            List<ConnectionReadDto> connections,
            LayoutDto layout){

        return ControlStructureReadDto.builder()
                .analysisId(analysisId)
                .components(components)
                .connections(connections)
                .layout(layout)
                .build();
    }
}