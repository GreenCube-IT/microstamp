package microstamp.step2.unit;

import microstamp.step2.client.MicroStampAuthClient;
import microstamp.step2.dto.component.ComponentReadDto;
import microstamp.step2.dto.connection.ConnectionReadDto;
import microstamp.step2.dto.controlstructure.ControlStructureReadDto;
import microstamp.step2.dto.interaction.InteractionReadDto;
import microstamp.step2.exception.Step2NotFoundException;
import microstamp.step2.entity.ControlStructureLayout;
import microstamp.step2.layout.Anchor;
import microstamp.step2.layout.ComponentLayout;
import microstamp.step2.layout.ConnectionLayout;
import microstamp.step2.layout.ControlStructureLayoutDocument;
import microstamp.step2.layout.Dimensions;
import microstamp.step2.layout.InteractionLayout;
import microstamp.step2.layout.Position;
import microstamp.step2.service.ComponentService;
import microstamp.step2.service.ConnectionService;
import microstamp.step2.service.ControlStructureLayoutService;
import microstamp.step2.service.EnvironmentService;
import microstamp.step2.service.InteractionService;
import microstamp.step2.service.impl.ControlStructureServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static microstamp.step2.enumeration.LayoutAnchorSide.bottom;
import static microstamp.step2.enumeration.LayoutAnchorSide.left;
import static microstamp.step2.enumeration.InteractionType.CONTROL_ACTION;
import static microstamp.step2.enumeration.Style.SOLID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ControlStructureReadServiceUnitTest {

    @InjectMocks
    private ControlStructureServiceImpl service;

    @Mock
    private ComponentService componentService;

    @Mock
    private ConnectionService connectionService;

    @Mock
    private InteractionService interactionService;

    @Mock
    private MicroStampAuthClient microStampAuthClient;

    @Mock
    private EnvironmentService environmentService;

    @Mock
    private ControlStructureLayoutService controlStructureLayoutService;

    @Test
    void returnsEmptySnapshotForExistingAnalysisWithoutStructure() {
        UUID analysisId = UUID.randomUUID();
        when(componentService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(controlStructureLayoutService.findByAnalysisId(analysisId)).thenReturn(null);

        ControlStructureReadDto result = service.findByAnalysisId(analysisId);

        assertEquals(analysisId, result.getAnalysisId());
        assertTrue(result.getComponents().isEmpty());
        assertTrue(result.getConnections().isEmpty());
        verify(microStampAuthClient).getAnalysisById(analysisId);
        verifyNoInteractions(environmentService);
    }

    @Test
    void returnsNullLayoutWhenStoredLayoutDocumentIsNull() {
        UUID analysisId = UUID.randomUUID();
        ControlStructureLayout storedLayout = new ControlStructureLayout();
        storedLayout.setAnalysisId(analysisId);

        when(componentService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(controlStructureLayoutService.findByAnalysisId(analysisId)).thenReturn(storedLayout);

        ControlStructureReadDto result = service.findByAnalysisId(analysisId);

        assertNull(result.getLayout());
        assertTrue(result.getComponents().isEmpty());
        assertTrue(result.getConnections().isEmpty());
    }

    @Test
    void returnsEmptyLayoutCollectionsWhenDomainSnapshotIsEmpty() {
        UUID analysisId = UUID.randomUUID();
        ControlStructureLayoutDocument document = new ControlStructureLayoutDocument(
                1,
                List.of(),
                List.of(),
                List.of());
        ControlStructureLayout storedLayout = new ControlStructureLayout();
        storedLayout.setAnalysisId(analysisId);
        storedLayout.setLayoutDocument(document);

        when(componentService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(controlStructureLayoutService.findByAnalysisId(analysisId)).thenReturn(storedLayout);

        ControlStructureReadDto result = service.findByAnalysisId(analysisId);

        assertTrue(result.getComponents().isEmpty());
        assertTrue(result.getConnections().isEmpty());
        assertNotNull(result.getLayout());
        assertEquals(1, result.getLayout().getSchemaVersion());
        assertTrue(result.getLayout().getComponentLayouts().isEmpty());
        assertTrue(result.getLayout().getConnectionLayouts().isEmpty());
        assertTrue(result.getLayout().getInteractionLayouts().isEmpty());
    }

    @Test
    void returnsComponentsConnectionsInteractionsAndEnvironment() {
        UUID analysisId = UUID.randomUUID();
        ComponentReadDto source = ComponentReadDto.builder()
                .id(UUID.randomUUID())
                .name("Controller")
                .code("C.01")
                .type("Controller")
                .isVisible(true)
                .border(SOLID)
                .build();
        ComponentReadDto target = ComponentReadDto.builder()
                .id(UUID.randomUUID())
                .name("Process")
                .code("P.01")
                .type("ControlledProcess")
                .isVisible(true)
                .border(SOLID)
                .father(source)
                .build();
        InteractionReadDto interaction = InteractionReadDto.builder()
                .id(UUID.randomUUID())
                .name("Start")
                .code("I.01")
                .interactionType(CONTROL_ACTION)
                .build();
        ConnectionReadDto connection = ConnectionReadDto.builder()
                .id(UUID.randomUUID())
                .code("Cn.01")
                .source(source)
                .target(target)
                .style(SOLID)
                .interactions(List.of(interaction))
                .build();
        ComponentReadDto environment = ComponentReadDto.builder()
                .id(UUID.randomUUID())
                .name("Environment")
                .code("Env")
                .type("Environment")
                .isVisible(true)
                .border(SOLID)
                .build();
        List<ComponentReadDto> components = List.of(source, target, environment);
        List<ConnectionReadDto> connections = List.of(connection);

        when(componentService.findByAnalysisId(analysisId)).thenReturn(components);
        when(connectionService.findByAnalysisId(analysisId)).thenReturn(connections);
        when(controlStructureLayoutService.findByAnalysisId(analysisId)).thenReturn(null);

        ControlStructureReadDto result = service.findByAnalysisId(analysisId);

        assertSame(components, result.getComponents());
        assertSame(connections, result.getConnections());
        assertEquals(1, result.getComponents().stream()
                .filter(component -> "Environment".equals(component.getType()))
                .count());
        assertSame(interaction, result.getConnections().getFirst().getInteractions().getFirst());
        assertSame(source, result.getConnections().getFirst().getSource());
        assertSame(target, result.getConnections().getFirst().getTarget());
        verifyNoInteractions(environmentService);
    }

    @Test
    void returnsLayoutFilteredToCurrentDomainIdsAndPreservesSchemaVersion() {
        UUID analysisId = UUID.randomUUID();
        UUID sourceId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        UUID connectionId = UUID.randomUUID();
        UUID interactionId = UUID.randomUUID();
        ComponentReadDto source = ComponentReadDto.builder()
                .id(sourceId)
                .name("Controller")
                .code("C.01")
                .type("Controller")
                .isVisible(true)
                .border(SOLID)
                .build();
        ComponentReadDto target = ComponentReadDto.builder()
                .id(targetId)
                .name("Process")
                .code("P.01")
                .type("ControlledProcess")
                .isVisible(true)
                .border(SOLID)
                .build();
        InteractionReadDto interaction = InteractionReadDto.builder()
                .id(interactionId)
                .name("Start")
                .code("I.01")
                .interactionType(CONTROL_ACTION)
                .build();
        ConnectionReadDto connection = ConnectionReadDto.builder()
                .id(connectionId)
                .code("Cn.01")
                .source(source)
                .target(target)
                .style(SOLID)
                .interactions(List.of(interaction))
                .build();

        ComponentLayout validComponentLayout = new ComponentLayout();
        validComponentLayout.setComponentId(sourceId);
        validComponentLayout.setPosition(new Position(120.0, 240.0));
        validComponentLayout.setDimensions(new Dimensions(280.0, 140.0));
        ComponentLayout staleComponentLayout = new ComponentLayout();
        staleComponentLayout.setComponentId(UUID.randomUUID());

        ConnectionLayout validConnectionLayout = new ConnectionLayout(
                connectionId,
                new Anchor(left, 0.25),
                new Anchor(bottom, 0.75));
        ConnectionLayout staleConnectionLayout = new ConnectionLayout(
                UUID.randomUUID(),
                new Anchor(left, 0.5),
                new Anchor(bottom, 0.5));

        InteractionLayout validInteractionLayout = new InteractionLayout(
                interactionId,
                0.4,
                new Position(8.0, -6.0));
        InteractionLayout staleInteractionLayout = new InteractionLayout(
                UUID.randomUUID(),
                0.5,
                new Position(0.0, 0.0));

        ControlStructureLayoutDocument document = new ControlStructureLayoutDocument(
                1,
                List.of(validComponentLayout, staleComponentLayout),
                List.of(validConnectionLayout, staleConnectionLayout),
                List.of(validInteractionLayout, staleInteractionLayout));
        ControlStructureLayout storedLayout = new ControlStructureLayout();
        storedLayout.setAnalysisId(analysisId);
        storedLayout.setLayoutDocument(document);

        when(componentService.findByAnalysisId(analysisId)).thenReturn(List.of(source, target));
        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of(connection));
        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of(interaction));
        when(controlStructureLayoutService.findByAnalysisId(analysisId)).thenReturn(storedLayout);

        ControlStructureReadDto result = service.findByAnalysisId(analysisId);

        assertNotNull(result.getLayout());
        assertEquals(1, result.getLayout().getSchemaVersion());
        assertEquals(List.of(validComponentLayout), result.getLayout().getComponentLayouts());
        assertEquals(List.of(validConnectionLayout), result.getLayout().getConnectionLayouts());
        assertEquals(List.of(validInteractionLayout), result.getLayout().getInteractionLayouts());
        assertSame(document.getComponentLayouts().getFirst(), result.getLayout().getComponentLayouts().getFirst());
        verify(controlStructureLayoutService).findByAnalysisId(analysisId);
    }

    @Test
    void doesNotReadStructureWhenAnalysisDoesNotExist() {
        UUID analysisId = UUID.randomUUID();
        doThrow(new Step2NotFoundException("Analysis", analysisId.toString()))
                .when(microStampAuthClient).getAnalysisById(analysisId);

        assertThrows(Step2NotFoundException.class, () -> service.findByAnalysisId(analysisId));

        verifyNoInteractions(
                componentService,
                connectionService,
                interactionService,
                environmentService,
                controlStructureLayoutService);
    }
}
