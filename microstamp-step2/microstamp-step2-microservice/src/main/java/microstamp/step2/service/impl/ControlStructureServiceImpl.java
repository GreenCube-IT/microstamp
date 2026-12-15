package microstamp.step2.service.impl;

import microstamp.step2.client.MicroStampAuthClient;
import microstamp.step2.dto.component.ComponentReadDto;
import microstamp.step2.dto.connection.ConnectionReadDto;
import microstamp.step2.dto.controlstructure.ControlStructureInsertDto;
import microstamp.step2.dto.controlstructure.ControlStructureReadDto;
import microstamp.step2.dto.interaction.InteractionReadDto;
import microstamp.step2.dto.layout.LayoutDocumentDto;
import microstamp.step2.exception.Step2InvalidLayoutException;
import microstamp.step2.layout.ComponentLayout;
import microstamp.step2.layout.ConnectionLayout;
import microstamp.step2.layout.ControlStructureLayoutDocument;
import microstamp.step2.layout.InteractionLayout;
import microstamp.step2.mapper.ControlStructureLayoutMapper;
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

        if (dto.getLayout() != null) {
            DatabaseDomainElements synchronizedElements = getDbElements(analysisId);
            validateLayoutReferences(dto.getLayout(), synchronizedElements);
            controlStructureLayoutService.insert(analysisId, dto.getLayout());
        }

        return buildReadDto(
                analysisId,
                componentService.findByAnalysisId(analysisId),
                connectionService.findByAnalysisId(analysisId),
                controlStructureLayoutService.findByAnalysisId(analysisId));
    }

    @Override
    @Transactional(readOnly = true)
    public ControlStructureReadDto findByAnalysisId(UUID analysisId) {
        microStampAuthClient.getAnalysisById(analysisId);

        DatabaseDomainElements dbElements = getDbElements(analysisId);
        LayoutDocumentDto dbLayoutDocument = controlStructureLayoutService.findByAnalysisId(analysisId);

        if(dbLayoutDocument == null)
            return buildReadDto(analysisId, dbElements.getDbComponents(), dbElements.getDbConnections(), null);

        ControlStructureLayoutDocument validDocument = filterDocument(dbElements, dbLayoutDocument);
        LayoutDocumentDto validDocumentDto = ControlStructureLayoutMapper.toLayoutDto(validDocument);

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

    private void validateLayoutReferences(
            LayoutDocumentDto layout,
            DatabaseDomainElements domainElements) {
        Set<UUID> componentIds = new HashSet<>();
        for (ComponentReadDto component : domainElements.getDbComponents()) {
            componentIds.add(component.getId());
        }

        Set<UUID> connectionIds = new HashSet<>();
        for (ConnectionReadDto connection : domainElements.getDbConnections()) {
            connectionIds.add(connection.getId());
        }

        Set<UUID> interactionIds = new HashSet<>();
        for (InteractionReadDto interaction : domainElements.getDbInteractions()) {
            interactionIds.add(interaction.getId());
        }

        if (layout.getComponentLayouts() != null) {
            for (ComponentLayout componentLayout : layout.getComponentLayouts()) {
                if (componentLayout == null
                        || componentLayout.getComponentId() == null
                        || !componentIds.contains(componentLayout.getComponentId())) {
                    throw new Step2InvalidLayoutException(
                            "Layout references a component outside the submitted analysis");
                }
            }
        }

        if (layout.getConnectionLayouts() != null) {
            for (ConnectionLayout connectionLayout : layout.getConnectionLayouts()) {
                if (connectionLayout == null
                        || connectionLayout.getConnectionId() == null
                        || !connectionIds.contains(connectionLayout.getConnectionId())) {
                    throw new Step2InvalidLayoutException(
                            "Layout references a connection outside the submitted analysis");
                }
            }
        }

        if (layout.getInteractionLayouts() != null) {
            for (InteractionLayout interactionLayout : layout.getInteractionLayouts()) {
                if (interactionLayout == null
                        || interactionLayout.getInteractionId() == null
                        || !interactionIds.contains(interactionLayout.getInteractionId())) {
                    throw new Step2InvalidLayoutException(
                            "Layout references an interaction outside the submitted analysis");
                }
            }
        }
    }

    private ControlStructureLayoutDocument filterDocument (DatabaseDomainElements dbElements, LayoutDocumentDto dbDocument) {

        List<ComponentLayout> componentLayouts = new ArrayList<>(
                dbDocument.getComponentLayouts() == null
                        ? Collections.emptyList()
                        : dbDocument.getComponentLayouts());
        List<ConnectionLayout> connectionLayouts = new ArrayList<>(
                dbDocument.getConnectionLayouts() == null
                        ? Collections.emptyList()
                        : dbDocument.getConnectionLayouts());
        List<InteractionLayout> interactionLayouts = new ArrayList<>(
                dbDocument.getInteractionLayouts() == null
                        ? Collections.emptyList()
                        : dbDocument.getInteractionLayouts());

        return  ControlStructureLayoutDocument.builder()
                .schemaVersion(dbDocument.getSchemaVersion())
                .componentLayouts(getValidComponentLayouts(dbElements.getDbComponents(), componentLayouts))
                .connectionLayouts(getValidConnectionLayouts(dbElements.getDbConnections(), connectionLayouts))
                .interactionLayouts(getValidInteractionLayouts(dbElements.getDbInteractions(), interactionLayouts))
                .build();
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
            LayoutDocumentDto layout){

        return ControlStructureReadDto.builder()
                .analysisId(analysisId)
                .components(components)
                .connections(connections)
                .layout(layout)
                .build();
    }
}