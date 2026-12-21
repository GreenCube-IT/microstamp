package microstamp.step2.unit;

import microstamp.step2.dto.component.ComponentReadDto;
import microstamp.step2.dto.connection.ConnectionReadDto;
import microstamp.step2.dto.controlstructure.ControlStructureInsertDto;
import microstamp.step2.dto.interaction.InteractionReadDto;
import microstamp.step2.dto.layout.AnchorInsertDto;
import microstamp.step2.dto.layout.ComponentLayoutInsertDto;
import microstamp.step2.dto.layout.ConnectionLayoutInsertDto;
import microstamp.step2.dto.layout.InteractionLayoutInsertDto;
import microstamp.step2.dto.layout.LayoutDocumentInsertDto;
import microstamp.step2.dto.layout.LayoutDocumentReadDto;
import microstamp.step2.exception.Step2InvalidLayoutException;
import microstamp.step2.layout.ComponentLayout;
import microstamp.step2.layout.ConnectionLayout;
import microstamp.step2.layout.ControlStructureLayoutDocument;
import microstamp.step2.layout.Dimensions;
import microstamp.step2.layout.InteractionLayout;
import microstamp.step2.layout.Position;
import microstamp.step2.service.impl.ControlStructureContext;
import microstamp.step2.service.impl.ControlStructureLayoutResolver;
import microstamp.step2.service.impl.DatabaseDomainElements;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static microstamp.step2.enumeration.LayoutAnchorSide.left;
import static microstamp.step2.enumeration.LayoutAnchorSide.top;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ControlStructureLayoutResolverUnitTest {

    private final ControlStructureLayoutResolver resolver = new ControlStructureLayoutResolver();

    @Test
    void resolvesCanvasReferencesAndPreservesBackendReferencesForSynchronizedSnapshot() {
        UUID analysisId = UUID.randomUUID();
        UUID componentCanvasId = UUID.randomUUID();
        UUID connectionCanvasId = UUID.randomUUID();
        UUID interactionCanvasId = UUID.randomUUID();
        UUID componentId = UUID.randomUUID();
        UUID connectionId = UUID.randomUUID();
        UUID interactionId = UUID.randomUUID();

        ControlStructureContext context = newContext(analysisId);
        context.getComponentCanvasIdToIdMap().put(componentCanvasId, componentId);
        context.getConnectionCanvasIdToIdMap().put(connectionCanvasId, connectionId);
        context.getInteractionCanvasIdToIdMap().put(interactionCanvasId, interactionId);

        ComponentReadDto component = ComponentReadDto.builder().id(componentId).build();
        ConnectionReadDto connection = ConnectionReadDto.builder().id(connectionId).build();
        InteractionReadDto interaction = InteractionReadDto.builder().id(interactionId).build();
        DatabaseDomainElements synchronizedElements = domainElements(
                List.of(component), List.of(connection), List.of(interaction));

        ComponentLayoutInsertDto componentLayout = new ComponentLayoutInsertDto();
        componentLayout.setCanvasId(componentCanvasId);
        componentLayout.setPosition(new Position(30.0, 40.0));
        componentLayout.setDimensions(new Dimensions(180.0, 72.0));
        ConnectionLayoutInsertDto connectionLayout = new ConnectionLayoutInsertDto();
        connectionLayout.setConnectionId(connectionId);
        connectionLayout.setSourceAnchor(new AnchorInsertDto(top, 0.5));
        connectionLayout.setTargetAnchor(new AnchorInsertDto(left, 0.25));
        InteractionLayoutInsertDto interactionLayout = new InteractionLayoutInsertDto();
        interactionLayout.setCanvasId(interactionCanvasId);
        interactionLayout.setDistance(0.4);
        interactionLayout.setLayoutOffset(new Position(8.0, -6.0));
        LayoutDocumentInsertDto input = new LayoutDocumentInsertDto(
                1,
                List.of(componentLayout),
                List.of(connectionLayout),
                List.of(interactionLayout));

        LayoutDocumentReadDto result = resolver.resolveForWrite(
                input, context, synchronizedElements);

        assertEquals(componentId, result.getComponentLayouts().getFirst().getComponentId());
        assertEquals(30.0, result.getComponentLayouts().getFirst().getPosition().getX());
        assertEquals(180.0, result.getComponentLayouts().getFirst().getDimensions().getWidth());
        assertEquals(connectionId, result.getConnectionLayouts().getFirst().getConnectionId());
        assertEquals(top, result.getConnectionLayouts().getFirst().getSourceAnchor().getSide());
        assertEquals(interactionId, result.getInteractionLayouts().getFirst().getInteractionId());
        assertEquals(0.4, result.getInteractionLayouts().getFirst().getDistance());
    }

    @Test
    void acceptsValidLayoutValuesIncludingBoundaryRatios() {
        ComponentLayoutInsertDto component = new ComponentLayoutInsertDto();
        component.setPosition(new Position(-30.0, 0.0));
        component.setDimensions(new Dimensions(1.0, 1.0));
        ConnectionLayoutInsertDto connection = new ConnectionLayoutInsertDto();
        connection.setSourceAnchor(new AnchorInsertDto(top, 0.0));
        connection.setTargetAnchor(new AnchorInsertDto(left, 1.0));
        InteractionLayoutInsertDto interaction = new InteractionLayoutInsertDto();
        interaction.setDistance(1.0);
        interaction.setLayoutOffset(new Position(0.0, -12.0));

        resolver.validateForWrite(new LayoutDocumentInsertDto(
                1, List.of(component), List.of(connection), List.of(interaction)));
    }

    @Test
    void rejectsUnsupportedSchemaVersions() {
        LayoutDocumentInsertDto layout = new LayoutDocumentInsertDto(
                2, List.of(), List.of(), List.of());

        assertThrows(Step2InvalidLayoutException.class,
                () -> resolver.validateForWrite(layout));
    }

    @Test
    void rejectsMissingAndNonFiniteComponentGeometry() {
        ComponentLayoutInsertDto missingPositionCoordinate = new ComponentLayoutInsertDto();
        missingPositionCoordinate.setPosition(new Position(null, 10.0));
        missingPositionCoordinate.setDimensions(new Dimensions(100.0, 50.0));

        ComponentLayoutInsertDto infiniteDimension = new ComponentLayoutInsertDto();
        infiniteDimension.setPosition(new Position(0.0, 0.0));
        infiniteDimension.setDimensions(new Dimensions(Double.POSITIVE_INFINITY, 50.0));

        assertInvalidGeometry(missingPositionCoordinate);
        assertInvalidGeometry(infiniteDimension);
    }

    @Test
    void rejectsMissingOrOutOfRangeAnchors() {
        ConnectionLayoutInsertDto missingAnchor = new ConnectionLayoutInsertDto();
        missingAnchor.setTargetAnchor(new AnchorInsertDto(left, 0.5));

        ConnectionLayoutInsertDto invalidRatio = new ConnectionLayoutInsertDto();
        invalidRatio.setSourceAnchor(new AnchorInsertDto(top, 1.1));
        invalidRatio.setTargetAnchor(new AnchorInsertDto(left, 0.5));

        assertInvalidConnectionLayout(missingAnchor);
        assertInvalidConnectionLayout(invalidRatio);
    }

    @Test
    void rejectsMissingOrOutOfRangeInteractionLayoutValues() {
        InteractionLayoutInsertDto missingDistance = new InteractionLayoutInsertDto();
        missingDistance.setLayoutOffset(new Position(0.0, 0.0));

        InteractionLayoutInsertDto invalidOffset = new InteractionLayoutInsertDto();
        invalidOffset.setDistance(0.5);
        invalidOffset.setLayoutOffset(new Position(Double.NaN, 0.0));

        InteractionLayoutInsertDto outOfRangeDistance = new InteractionLayoutInsertDto();
        outOfRangeDistance.setDistance(-0.1);
        outOfRangeDistance.setLayoutOffset(new Position(0.0, 0.0));

        assertInvalidInteractionLayout(missingDistance);
        assertInvalidInteractionLayout(invalidOffset);
        assertInvalidInteractionLayout(outOfRangeDistance);
    }

    @Test
    void resolveForWriteRejectsInvalidDistanceAsInvalidLayout() {
        InteractionLayoutInsertDto interaction = new InteractionLayoutInsertDto();
        interaction.setInteractionId(UUID.randomUUID());
        interaction.setDistance(1.1);
        interaction.setLayoutOffset(new Position(0.0, 0.0));

        assertThrows(Step2InvalidLayoutException.class,
                () -> resolver.resolveForWrite(
                        new LayoutDocumentInsertDto(
                                1, List.of(), List.of(), List.of(interaction)),
                        newContext(UUID.randomUUID()),
                        domainElements(List.of(), List.of(), List.of())));
    }

    @Test
    void rejectsTemporaryReferencesThatCannotBeResolved() {
        UUID analysisId = UUID.randomUUID();
        ControlStructureContext context = newContext(analysisId);
        ComponentLayoutInsertDto componentLayout = new ComponentLayoutInsertDto();
        componentLayout.setCanvasId(UUID.randomUUID());
        componentLayout.setPosition(new Position(30.0, 40.0));
        componentLayout.setDimensions(new Dimensions(180.0, 72.0));
        LayoutDocumentInsertDto input = new LayoutDocumentInsertDto(
                1, List.of(componentLayout), List.of(), List.of());

        assertThrows(
                Step2InvalidLayoutException.class,
                () -> resolver.resolveForWrite(input, context, domainElements(
                        List.of(), List.of(), List.of())));
    }

    @Test
    void filtersStaleReferencesFromReadProjectionWithoutChangingSchemaVersion() {
        UUID componentId = UUID.randomUUID();
        UUID connectionId = UUID.randomUUID();
        UUID interactionId = UUID.randomUUID();
        ComponentLayout validComponent = new ComponentLayout();
        validComponent.setComponentId(componentId);
        ComponentLayout staleComponent = new ComponentLayout();
        staleComponent.setComponentId(UUID.randomUUID());
        ConnectionLayout validConnection = new ConnectionLayout(connectionId, null, null);
        ConnectionLayout staleConnection = new ConnectionLayout(UUID.randomUUID(), null, null);
        InteractionLayout validInteraction = new InteractionLayout(interactionId, 0.4, null);
        InteractionLayout staleInteraction = new InteractionLayout(UUID.randomUUID(), 0.5, null);

        ControlStructureLayoutDocument result = resolver.filterForRead(
                domainElements(
                        List.of(ComponentReadDto.builder().id(componentId).build()),
                        List.of(ConnectionReadDto.builder().id(connectionId).build()),
                        List.of(InteractionReadDto.builder().id(interactionId).build())),
                LayoutDocumentReadDto.builder()
                        .schemaVersion(1)
                        .componentLayouts(List.of(validComponent, staleComponent))
                        .connectionLayouts(List.of(validConnection, staleConnection))
                        .interactionLayouts(List.of(validInteraction, staleInteraction))
                        .build());

        assertEquals(1, result.getSchemaVersion());
        assertEquals(List.of(validComponent), result.getComponentLayouts());
        assertEquals(List.of(validConnection), result.getConnectionLayouts());
        assertEquals(List.of(validInteraction), result.getInteractionLayouts());
    }

    private ControlStructureContext newContext(UUID analysisId) {
        ControlStructureInsertDto input = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .components(List.of())
                .connections(List.of())
                .build();
        return new ControlStructureContext(input, domainElements(List.of(), List.of(), List.of()));
    }

    private DatabaseDomainElements domainElements(
            List<ComponentReadDto> components,
            List<ConnectionReadDto> connections,
            List<InteractionReadDto> interactions) {
        return DatabaseDomainElements.builder()
                .dbComponents(components)
                .dbConnections(connections)
                .dbInteractions(interactions)
                .build();
    }

    private void assertInvalidGeometry(ComponentLayoutInsertDto component) {
        assertThrows(Step2InvalidLayoutException.class,
                () -> resolver.validateForWrite(new LayoutDocumentInsertDto(
                        1, List.of(component), List.of(), List.of())));
    }

    private void assertInvalidConnectionLayout(ConnectionLayoutInsertDto connection) {
        assertThrows(Step2InvalidLayoutException.class,
                () -> resolver.validateForWrite(new LayoutDocumentInsertDto(
                        1, List.of(), List.of(connection), List.of())));
    }

    private void assertInvalidInteractionLayout(InteractionLayoutInsertDto interaction) {
        assertThrows(Step2InvalidLayoutException.class,
                () -> resolver.validateForWrite(new LayoutDocumentInsertDto(
                        1, List.of(), List.of(), List.of(interaction))));
    }
}
