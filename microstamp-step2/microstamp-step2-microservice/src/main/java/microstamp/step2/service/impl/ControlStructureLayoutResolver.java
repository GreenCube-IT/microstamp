package microstamp.step2.service.impl;

import microstamp.step2.dto.component.ComponentReadDto;
import microstamp.step2.dto.connection.ConnectionReadDto;
import microstamp.step2.dto.interaction.InteractionReadDto;
import microstamp.step2.dto.layout.AnchorInsertDto;
import microstamp.step2.dto.layout.ComponentLayoutInsertDto;
import microstamp.step2.dto.layout.ConnectionLayoutInsertDto;
import microstamp.step2.dto.layout.InteractionLayoutInsertDto;
import microstamp.step2.dto.layout.LayoutDocumentInsertDto;
import microstamp.step2.dto.layout.LayoutDocumentReadDto;
import microstamp.step2.exception.Step2InvalidLayoutException;
import microstamp.step2.layout.Anchor;
import microstamp.step2.layout.ComponentLayout;
import microstamp.step2.layout.ConnectionLayout;
import microstamp.step2.layout.ControlStructureLayoutDocument;
import microstamp.step2.layout.Dimensions;
import microstamp.step2.layout.InteractionLayout;
import microstamp.step2.layout.Position;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public class ControlStructureLayoutResolver {

    private static final int SUPPORTED_SCHEMA_VERSION = 1;

    public void validateForWrite(LayoutDocumentInsertDto layout) {
        if (layout == null) {
            throw new Step2InvalidLayoutException("Layout document is required");
        }
        if (layout.getSchemaVersion() != SUPPORTED_SCHEMA_VERSION) {
            throw new Step2InvalidLayoutException(
                    "Unsupported layout schema version: " + layout.getSchemaVersion());
        }
        if (layout.getComponentLayouts() == null
                || layout.getConnectionLayouts() == null
                || layout.getInteractionLayouts() == null) {
            throw new Step2InvalidLayoutException("Layout collections are required");
        }

        for (int i = 0; i < layout.getComponentLayouts().size(); i++) {
            ComponentLayoutInsertDto component = layout.getComponentLayouts().get(i);
            if (component == null) {
                throw new Step2InvalidLayoutException(
                        "Component layout entry at index " + i + " is required");
            }
            validatePosition(component.getPosition(), "componentLayouts[" + i + "].position");
            validateDimensions(component.getDimensions(), "componentLayouts[" + i + "].dimensions");
        }

        for (int i = 0; i < layout.getConnectionLayouts().size(); i++) {
            ConnectionLayoutInsertDto connection = layout.getConnectionLayouts().get(i);
            if (connection == null) {
                throw new Step2InvalidLayoutException(
                        "Connection layout entry at index " + i + " is required");
            }
            validateAnchor(connection.getSourceAnchor(),
                    "connectionLayouts[" + i + "].sourceAnchor");
            validateAnchor(connection.getTargetAnchor(),
                    "connectionLayouts[" + i + "].targetAnchor");
        }

        for (int i = 0; i < layout.getInteractionLayouts().size(); i++) {
            InteractionLayoutInsertDto interaction = layout.getInteractionLayouts().get(i);
            if (interaction == null) {
                throw new Step2InvalidLayoutException(
                        "Interaction layout entry at index " + i + " is required");
            }
            validateRange(interaction.getDistance(), "interactionLayouts[" + i + "].distance");
            validatePosition(interaction.getLayoutOffset(),
                    "interactionLayouts[" + i + "].layoutOffset");
        }
    }

    public LayoutDocumentReadDto resolveForWrite(
            LayoutDocumentInsertDto layout,
            ControlStructureContext context,
            DatabaseDomainElements synchronizedElements) {
        validateForWrite(layout);

        Set<UUID> validComponentIds = new HashSet<>();
        for (ComponentReadDto component : synchronizedElements.getDbComponents()) {
            validComponentIds.add(component.getId());
        }

        Set<UUID> validConnectionIds = new HashSet<>();
        for (ConnectionReadDto connection : synchronizedElements.getDbConnections()) {
            validConnectionIds.add(connection.getId());
        }

        Set<UUID> validInteractionIds = new HashSet<>();
        for (InteractionReadDto interaction : synchronizedElements.getDbInteractions()) {
            validInteractionIds.add(interaction.getId());
        }

        List<ComponentLayout> componentLayouts = layout.getComponentLayouts().stream()
                .map(item -> toComponentLayout(item, context, validComponentIds))
                .toList();
        List<ConnectionLayout> connectionLayouts = layout.getConnectionLayouts().stream()
                .map(item -> toConnectionLayout(item, context, validConnectionIds))
                .toList();
        List<InteractionLayout> interactionLayouts = layout.getInteractionLayouts().stream()
                .map(item -> toInteractionLayout(item, context, validInteractionIds))
                .toList();

        return LayoutDocumentReadDto.builder()
                .schemaVersion(layout.getSchemaVersion())
                .componentLayouts(componentLayouts)
                .connectionLayouts(connectionLayouts)
                .interactionLayouts(interactionLayouts)
                .build();
    }

    public ControlStructureLayoutDocument filterForRead(
            DatabaseDomainElements dbElements,
            LayoutDocumentReadDto dbDocument) {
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

        return ControlStructureLayoutDocument.builder()
                .schemaVersion(dbDocument.getSchemaVersion())
                .componentLayouts(getValidComponentLayouts(
                        dbElements.getDbComponents(), componentLayouts))
                .connectionLayouts(getValidConnectionLayouts(
                        dbElements.getDbConnections(), connectionLayouts))
                .interactionLayouts(getValidInteractionLayouts(
                        dbElements.getDbInteractions(), interactionLayouts))
                .build();
    }

    private ComponentLayout toComponentLayout(
            ComponentLayoutInsertDto layout,
            ControlStructureContext context,
            Set<UUID> validComponentIds) {
        UUID componentId = resolveSingleLayoutReference(
                layout.getComponentId(),
                layout.getCanvasId(),
                context.getComponentCanvasIdToIdMap(),
                validComponentIds,
                "component");
        ComponentLayout resolved = new ComponentLayout();
        resolved.setComponentId(componentId);
        resolved.setPosition(copyPosition(layout.getPosition()));
        resolved.setDimensions(copyDimensions(layout.getDimensions()));
        return resolved;
    }

    private ConnectionLayout toConnectionLayout(
            ConnectionLayoutInsertDto layout,
            ControlStructureContext context,
            Set<UUID> validConnectionIds) {
        UUID connectionId = resolveSingleLayoutReference(
                layout.getConnectionId(),
                layout.getCanvasId(),
                context.getConnectionCanvasIdToIdMap(),
                validConnectionIds,
                "connection");
        return new ConnectionLayout(
                connectionId,
                toAnchor(layout.getSourceAnchor()),
                toAnchor(layout.getTargetAnchor()));
    }

    private InteractionLayout toInteractionLayout(
            InteractionLayoutInsertDto layout,
            ControlStructureContext context,
            Set<UUID> validInteractionIds) {
        UUID interactionId = resolveSingleLayoutReference(
                layout.getInteractionId(),
                layout.getCanvasId(),
                context.getInteractionCanvasIdToIdMap(),
                validInteractionIds,
                "interaction");
        return new InteractionLayout(
                interactionId,
                layout.getDistance(),
                copyPosition(layout.getLayoutOffset()));
    }

    private UUID resolveSingleLayoutReference(
            UUID payloadBackendId,
            UUID canvasId,
            Map<UUID, UUID> canvasIdToBackendId,
            Set<UUID> validBackendIds,
            String elementType) {
        if ((payloadBackendId == null) == (canvasId == null)) {
            throw new Step2InvalidLayoutException(
                    "Each " + elementType + " layout entry must specify exactly one backend ID or canvasId");
        }

        UUID resolvedId = payloadBackendId;
        if (canvasId != null) {
            resolvedId = canvasIdToBackendId.get(canvasId);
            if (resolvedId == null) {
                throw new Step2InvalidLayoutException(
                        "Layout references an unknown canvasId for " + elementType);
            }
        }

        if (!validBackendIds.contains(resolvedId)) {
            throw new Step2InvalidLayoutException(
                    "Layout references a " + elementType + " outside the submitted analysis");
        }
        return resolvedId;
    }

    private Position copyPosition(Position position) {
        return position == null ? null : new Position(position.getX(), position.getY());
    }

    private Anchor toAnchor(AnchorInsertDto anchor) {
        return new Anchor(anchor.getSide(), anchor.getRatio());
    }

    private void validatePosition(Position position, String field) {
        if (position == null) {
            throw new Step2InvalidLayoutException(field + " is required");
        }
        validateFinite(position.getX(), field + ".x");
        validateFinite(position.getY(), field + ".y");
    }

    private void validateDimensions(Dimensions dimensions, String field) {
        if (dimensions == null) {
            throw new Step2InvalidLayoutException(field + " is required");
        }
        validatePositiveFinite(dimensions.getWidth(), field + ".width");
        validatePositiveFinite(dimensions.getHeight(), field + ".height");
    }

    private void validateAnchor(AnchorInsertDto anchor, String field) {
        if (anchor == null) {
            throw new Step2InvalidLayoutException(field + " is required");
        }
        if (anchor.getSide() == null) {
            throw new Step2InvalidLayoutException(field + ".side is required");
        }
        validateRange(anchor.getRatio(), field + ".ratio");
    }

    private void validateRange(Double value, String field) {
        validateFinite(value, field);
        if (value < 0.0 || value > 1.0) {
            throw new Step2InvalidLayoutException(field + " must be between 0 and 1");
        }
    }

    private void validatePositiveFinite(Double value, String field) {
        validateFinite(value, field);
        if (value <= 0.0) {
            throw new Step2InvalidLayoutException(field + " must be greater than 0");
        }
    }

    private void validateFinite(Double value, String field) {
        if (value == null || !Double.isFinite(value)) {
            throw new Step2InvalidLayoutException(field + " must be a finite number");
        }
    }

    private Dimensions copyDimensions(Dimensions dimensions) {
        return dimensions == null
                ? null
                : new Dimensions(dimensions.getWidth(), dimensions.getHeight());
    }

    private List<ComponentLayout> getValidComponentLayouts(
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
            if (dbComponentsSet.contains(componentLayout.getComponentId())) {
                validLayouts.add(componentLayout);
            }
        }

        return validLayouts;
    }

    private List<ConnectionLayout> getValidConnectionLayouts(
            List<ConnectionReadDto> dbConnections,
            List<ConnectionLayout> connectionLayouts) {
        Set<UUID> dbConnectionsSet = new HashSet<>();
        List<ConnectionLayout> validLayouts = new LinkedList<>();

        if (!dbConnections.isEmpty()) {
            for (ConnectionReadDto dbConnection : dbConnections) {
                dbConnectionsSet.add(dbConnection.getId());
            }
        }

        for (ConnectionLayout connectionLayout : connectionLayouts) {
            if (dbConnectionsSet.contains(connectionLayout.getConnectionId())) {
                validLayouts.add(connectionLayout);
            }
        }

        return validLayouts;
    }

    private List<InteractionLayout> getValidInteractionLayouts(
            List<InteractionReadDto> dbInteractions,
            List<InteractionLayout> interactionLayouts) {
        Set<UUID> dbInteractionsSet = new HashSet<>();
        List<InteractionLayout> validLayouts = new LinkedList<>();

        if (!dbInteractions.isEmpty()) {
            for (InteractionReadDto dbInteraction : dbInteractions) {
                dbInteractionsSet.add(dbInteraction.getId());
            }
        }

        for (InteractionLayout interactionLayout : interactionLayouts) {
            if (dbInteractionsSet.contains(interactionLayout.getInteractionId())) {
                validLayouts.add(interactionLayout);
            }
        }

        return validLayouts;
    }
}
