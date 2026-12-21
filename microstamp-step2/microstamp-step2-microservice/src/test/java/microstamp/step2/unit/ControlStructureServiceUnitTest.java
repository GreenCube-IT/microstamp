package microstamp.step2.unit;

import microstamp.step2.client.MicroStampAuthClient;
import microstamp.step2.dto.component.ComponentInsertDto;
import microstamp.step2.dto.component.ComponentReadDto;
import microstamp.step2.dto.component.ComponentUpdateDto;
import microstamp.step2.dto.connection.ConnectionInsertDto;
import microstamp.step2.dto.connection.ConnectionReadDto;
import microstamp.step2.dto.controlstructure.ControlStructureInsertDto;
import microstamp.step2.dto.controlstructure.ControlStructureReadDto;
import microstamp.step2.dto.component.FacadeComponentInsertDto;
import microstamp.step2.dto.connection.FacadeConnectionInsertDto;
import microstamp.step2.dto.environment.EnvironmentReadDto;
import microstamp.step2.dto.interaction.FacadeInteractionInsertDto;
import microstamp.step2.dto.interaction.InteractionReadDto;
import microstamp.step2.dto.layout.AnchorInsertDto;
import microstamp.step2.dto.layout.ComponentLayoutInsertDto;
import microstamp.step2.dto.layout.ConnectionLayoutInsertDto;
import microstamp.step2.dto.layout.LayoutDocumentReadDto;
import microstamp.step2.dto.layout.LayoutDocumentInsertDto;
import microstamp.step2.dto.layout.InteractionLayoutInsertDto;
import microstamp.step2.enumeration.LayoutAnchorSide;
import microstamp.step2.exception.Step2InvalidLayoutException;
import microstamp.step2.exception.Step2NotFoundException;
import microstamp.step2.layout.ComponentLayout;
import microstamp.step2.layout.ConnectionLayout;
import microstamp.step2.layout.Dimensions;
import microstamp.step2.layout.InteractionLayout;
import microstamp.step2.layout.Position;
import microstamp.step2.service.ComponentService;
import microstamp.step2.service.ConnectionService;
import microstamp.step2.service.ControlStructureLayoutService;
import microstamp.step2.service.EnvironmentService;
import microstamp.step2.service.InteractionService;
import microstamp.step2.service.impl.ControlStructureServiceImpl;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static microstamp.step2.enumeration.ComponentType.*;
import static microstamp.step2.enumeration.InteractionType.*;
import static microstamp.step2.enumeration.Style.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class ControlStructureServiceUnitTest {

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
    @DisplayName("When analysis is not found > Throw an exception")
    void whenAnalysisIsNotFoundThrowAnException() {
        UUID analysisId = UUID.randomUUID();
        ControlStructureInsertDto dto = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .build();

        doThrow(new Step2NotFoundException("Analysis not found", analysisId.toString()))
                .when(microStampAuthClient).getAnalysisById(analysisId);

        assertThrows(Step2NotFoundException.class, () -> service.saveControlStructure(dto));
        verify(componentService, never()).findByAnalysisId(any());
    }

    @Test
    @DisplayName("When a new component is added to payload > insert component successfully")
    void whenNewComponentIsAddedShouldInsertComponentSuccessfully() {
        // ARRANGE
        UUID analysisId = UUID.randomUUID();
        UUID newCompId = UUID.randomUUID();

        // Payload brings a new component
        FacadeComponentInsertDto newComponentInsertDto = FacadeComponentInsertDto.builder()
                .code("C.01")
                .name("New Controller")
                .border(SOLID)
                .isVisible(true)
                .type(CONTROLLER)
                .build();

        ControlStructureInsertDto payload = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .components(List.of(newComponentInsertDto))
                .connections(List.of())
                .build();

        // Clean Db mocks
        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(componentService.findByAnalysisId(analysisId)).thenReturn(List.of());

        // Return mock
        ComponentReadDto createdComponentDto = ComponentReadDto.builder()
                .id(newCompId)
                .code("C.01")
                .name("New Controller")
                .border(SOLID)
                .isVisible(true)
                .type("Controller")
                .build();

        when(componentService.insertAfterAnalysisValidation(any())).thenReturn(createdComponentDto);

        // ACT
        service.saveControlStructure(payload);

        // ASSERT
        verify(componentService, times(1)).insertAfterAnalysisValidation(argThat(dto ->
                dto != null
                        && "C.01".equals(dto.getCode())
                        && "New Controller".equals(dto.getName())
                        && analysisId.equals(dto.getAnalysisId())
        ));
    }

    @Test
    @DisplayName("When a new connection is added to payload > insert connection successfully")
    void whenNewConnectionIsAddedShouldInsertConnectionSuccessfully() {
        // ARRANGE
        UUID analysisId = UUID.randomUUID();
        UUID sourceId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        UUID newConnectionId = UUID.randomUUID();

        // Persisted db components mocks
        ComponentReadDto sourceDto = ComponentReadDto.builder()
                .id(sourceId).code("C.01").border(SOLID).isVisible(true).type("Controller").build();

        ComponentReadDto targetDto = ComponentReadDto.builder()
                .id(targetId).code("C.02").border(SOLID).isVisible(true).type("Controlled_Process").build();

        FacadeComponentInsertDto sourceInsertDto = FacadeComponentInsertDto.builder()
                .id(sourceId).code("C.01").border(SOLID).isVisible(true).type(CONTROLLER).build();

        FacadeComponentInsertDto targetInsertDto = FacadeComponentInsertDto.builder()
                .id(targetId).code("C.02").border(SOLID).isVisible(true).type(CONTROLLED_PROCESS).build();

        // Payload bringing one connection
        FacadeConnectionInsertDto newConnectionInsertDto = FacadeConnectionInsertDto.builder()
                .code("Cn.01")
                .sourceCode("C.01")
                .targetCode("C.02")
                .style(DASHED)
                .interactions(List.of())
                .build();

        ControlStructureInsertDto payload = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .components(List.of(sourceInsertDto, targetInsertDto))
                .connections(List.of(newConnectionInsertDto))
                .build();

        // Db mocks (still missing a connection)
        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(componentService.findByAnalysisId(analysisId)).thenReturn(List.of(sourceDto, targetDto));

        ConnectionReadDto createdConnectionDto = ConnectionReadDto.builder()
                .id(newConnectionId)
                .code("Cn.01")
                .source(sourceDto)
                .target(targetDto)
                .style(DASHED)
                .interactions(List.of())
                .build();

        when(connectionService.insertAfterAnalysisValidation(any())).thenReturn(createdConnectionDto);

        // ACT
        service.saveControlStructure(payload);

        // ASSERT
        verify(connectionService, times(1)).insertAfterAnalysisValidation(argThat(dto ->
                dto != null
                        && "Cn.01".equals(dto.getCode())
                        && sourceId.equals(dto.getSourceId())
                        && targetId.equals(dto.getTargetId())
                        && DASHED.equals(dto.getStyle())
        ));
    }

    @Test
    @DisplayName("When a new interaction is added to a connection > insert interaction successfully")
    void whenNewInteractionIsAddedShouldInsertInteractionSuccessfully() {
        // ARRANGE
        UUID analysisId = UUID.randomUUID();
        UUID sourceId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        UUID connId = UUID.randomUUID();

        ComponentReadDto sourceDto = ComponentReadDto.builder()
                .id(sourceId).code("C.01").border(SOLID).isVisible(true).type("Controller").build();

        ComponentReadDto targetDto = ComponentReadDto.builder()
                .id(targetId).code("C.02").border(SOLID).isVisible(true).type("Controlled_Process").build();

        FacadeComponentInsertDto sourceInsertDto = FacadeComponentInsertDto.builder()
                .id(sourceId).code("C.01").border(SOLID).isVisible(true).type(CONTROLLER).build();

        FacadeComponentInsertDto targetInsertDto = FacadeComponentInsertDto.builder()
                .id(targetId).code("C.02").border(SOLID).isVisible(true).type(CONTROLLED_PROCESS).build();

        // New interaction Dto
        FacadeInteractionInsertDto newInteractionInsertDto = new FacadeInteractionInsertDto();
        newInteractionInsertDto.setCode("IN.01");
        newInteractionInsertDto.setName("Control Action 1");

        // Payload bringing the connection + interaction
        FacadeConnectionInsertDto connectionInsertDto = FacadeConnectionInsertDto.builder()
                .id(connId)
                .code("Cn.01")
                .sourceCode("C.01")
                .targetCode("C.02")
                .style(SOLID)
                .interactions(List.of(newInteractionInsertDto))
                .build();

        ControlStructureInsertDto payload = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .components(List.of(sourceInsertDto, targetInsertDto))
                .connections(List.of(connectionInsertDto))
                .build();

        // Persisted connection in Db
        ConnectionReadDto existingConnectionReadDto = ConnectionReadDto.builder()
                .id(connId)
                .code("Cn.01")
                .source(sourceDto)
                .target(targetDto)
                .style(SOLID)
                .interactions(List.of())
                .build();

        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of(existingConnectionReadDto));
        when(componentService.findByAnalysisId(analysisId)).thenReturn(List.of(sourceDto, targetDto));

        // ACT
        service.saveControlStructure(payload);

        // ASSERT
        verify(interactionService, times(1)).insert(argThat(dto ->
                dto != null
                        && "IN.01".equals(dto.getCode())
                        && connId.equals(dto.getConnectionId())
        ));
    }

    @Test
    @DisplayName("When control structure contains new elements > Insert all elements successfully")
    void whenControlStructureContainsNewElementsInsertAllElementsSuccessfully() {
        UUID analysisId = UUID.randomUUID();
        UUID generatedCompId1 = UUID.randomUUID();
        UUID generatedCompId2 = UUID.randomUUID();
        UUID generatedConnId = UUID.randomUUID();

        // 1. Incoming DTOs without IDs
        FacadeComponentInsertDto newComp1 = new FacadeComponentInsertDto();
        newComp1.setCode("C.01");
        newComp1.setName("Driver");
        newComp1.setBorder(SOLID);
        newComp1.setIsVisible(true);
        newComp1.setType(CONTROLLER);

        FacadeComponentInsertDto newComp2 = new FacadeComponentInsertDto();
        newComp2.setCode("C.02");
        newComp2.setName("Car");
        newComp2.setBorder(DASHED);
        newComp2.setIsVisible(false);
        newComp2.setType(CONTROLLED_PROCESS);

        FacadeInteractionInsertDto newInteraction = new FacadeInteractionInsertDto();
        newInteraction.setCode("I.01");
        newInteraction.setName("Speed up");
        newInteraction.setInteractionType(CONTROL_ACTION);

        FacadeConnectionInsertDto newConnection = new FacadeConnectionInsertDto();
        newConnection.setCode("Cn.01");
        newConnection.setSourceCode("C.01");
        newConnection.setTargetCode("C.02");
        newConnection.setStyle(SOLID);
        newConnection.setInteractions(List.of(newInteraction));

        ControlStructureInsertDto payload = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .components(List.of(newComp1, newComp2))
                .connections(List.of(newConnection))
                .build();

        // 2. Current State DB Mocks
        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(componentService.findByAnalysisId(analysisId)).thenReturn(List.of());

        // 3. Component Insertion Mocks
        ComponentReadDto compRead1 = ComponentReadDto.builder().id(generatedCompId1).code("C.01").build();
        ComponentReadDto compRead2 = ComponentReadDto.builder().id(generatedCompId2).code("C.02").build();

        when(componentService.insertAfterAnalysisValidation(argThat(dto -> dto != null && "C.01".equals(dto.getCode())))).thenReturn(compRead1);
        when(componentService.insertAfterAnalysisValidation(argThat(dto -> dto != null && "C.02".equals(dto.getCode())))).thenReturn(compRead2);

        // 4. Connection Insertion Mock
        ConnectionReadDto connRead = ConnectionReadDto.builder().id(generatedConnId).code("Cn.01").build();
        when(connectionService.insertAfterAnalysisValidation(any(ConnectionInsertDto.class))).thenReturn(connRead);

        // Act
        service.saveControlStructure(payload);

        // Assert
        verify(microStampAuthClient, times(1)).getAnalysisById(analysisId);
        verify(componentService).insertAfterAnalysisValidation(argThat(dto ->
                dto != null
                        && "C.01".equals(dto.getCode())
                        && "Driver".equals(dto.getName())
                        && SOLID.equals(dto.getBorder())
                        && Boolean.TRUE.equals(dto.getIsVisible())
                        && CONTROLLER.equals(dto.getType())
                        && analysisId.equals(dto.getAnalysisId())
        ));
        verify(componentService).insertAfterAnalysisValidation(argThat(dto ->
                dto != null
                        && "C.02".equals(dto.getCode())
                        && "Car".equals(dto.getName())
                        && DASHED.equals(dto.getBorder())
                        && Boolean.FALSE.equals(dto.getIsVisible())
                        && CONTROLLED_PROCESS.equals(dto.getType())
                        && analysisId.equals(dto.getAnalysisId())
        ));
        verify(connectionService).insertAfterAnalysisValidation(argThat(dto ->
                dto != null
                        && "Cn.01".equals(dto.getCode())
                        && generatedCompId1.equals(dto.getSourceId())
                        && generatedCompId2.equals(dto.getTargetId())
                        && SOLID.equals(dto.getStyle())
                        && analysisId.equals(dto.getAnalysisId())
        ));
        verify(interactionService).insert(argThat(dto ->
                dto != null
                        && "I.01".equals(dto.getCode())
                        && "Speed up".equals(dto.getName())
                        && CONTROL_ACTION.equals(dto.getInteractionType())
                        && generatedConnId.equals(dto.getConnectionId())
        ));
    }

    @Test
    @DisplayName("When updating existing elements > Call update on services successfully")
    void whenUpdatingExistingElementsCallUpdateOnServicesSuccessfully() {
        UUID analysisId = UUID.randomUUID();
        UUID compId = UUID.randomUUID();
        UUID connId = UUID.randomUUID();
        UUID interactionId = UUID.randomUUID();

        // Existing DTOs with ID
        FacadeComponentInsertDto existingComp = new FacadeComponentInsertDto();
        existingComp.setId(compId);
        existingComp.setCode("C.01");
        existingComp.setName("Updated driver");
        existingComp.setBorder(DASHED);
        existingComp.setIsVisible(false);
        existingComp.setType(CONTROLLER);

        FacadeInteractionInsertDto existingInteraction = new FacadeInteractionInsertDto();
        existingInteraction.setId(interactionId);
        existingInteraction.setCode("I.01");
        existingInteraction.setName("Speed up");
        existingInteraction.setInteractionType(CONTROL_ACTION);

        FacadeConnectionInsertDto existingConnection = new FacadeConnectionInsertDto();
        existingConnection.setId(connId);
        existingConnection.setCode("Cn.01");
        existingConnection.setSourceCode("C.01");
        existingConnection.setTargetCode("C.01");
        existingConnection.setStyle(SOLID);
        existingConnection.setInteractions(List.of(existingInteraction));

        ControlStructureInsertDto payload = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .components(List.of(existingComp))
                .connections(List.of(existingConnection))
                .build();

        // Current Db state mocks
        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of(
                InteractionReadDto.builder()
                        .id(interactionId)
                        .code("I.01")
                        .name("Old action")
                        .interactionType(FEEDBACK)
                        .build()
        ));
        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of(
                ConnectionReadDto.builder()
                        .id(connId)
                        .code("Cn.01")
                        .source(ComponentReadDto.builder().id(compId).code("C.01").build())
                        .target(ComponentReadDto.builder().id(compId).code("C.01").build())
                        .style(DASHED)
                        .build()
        ));
        when(componentService.findByAnalysisId(analysisId)).thenReturn(List.of(
                ComponentReadDto.builder()
                        .id(compId)
                        .code("C.01")
                        .name("Old driver")
                        .border(SOLID)
                        .isVisible(true)
                        .type("Controller")
                        .build()
        ));

        // Act
        service.saveControlStructure(payload);

        // Assert
        verify(componentService).update(eq(compId), argThat(dto ->
                dto != null
                        && "Updated driver".equals(dto.getName())
                        && "C.01".equals(dto.getCode())
                        && DASHED.equals(dto.getBorder())
                        && Boolean.FALSE.equals(dto.getIsVisible())
                        && CONTROLLER.equals(dto.getType())
        ));
        verify(connectionService).update(eq(connId), argThat(dto ->
                dto != null
                        && "Cn.01".equals(dto.getCode())
                        && compId.equals(dto.getSourceId())
                        && compId.equals(dto.getTargetId())
                        && SOLID.equals(dto.getStyle())
        ));
        verify(interactionService).update(eq(interactionId), argThat(dto ->
                dto != null
                        && "I.01".equals(dto.getCode())
                        && "Speed up".equals(dto.getName())
                        && CONTROL_ACTION.equals(dto.getInteractionType())
        ));
    }

    @Test
    @DisplayName("When elements are omitted in payload > Clean up missing elements from database")
    void whenElementsAreOmittedInPayloadCleanUpMissingElementsFromDatabase() {
        UUID analysisId = UUID.randomUUID();
        UUID oldCompId = UUID.randomUUID();
        UUID oldConnId = UUID.randomUUID();
        UUID oldInteractionId = UUID.randomUUID();

        // Empty payload sent
        ControlStructureInsertDto emptyPayload = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .components(List.of())
                .connections(List.of())
                .build();

        // Previous DB records
        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of(
                InteractionReadDto.builder().id(oldInteractionId).build()
        ));
        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of(
                ConnectionReadDto.builder().id(oldConnId).build()
        ));
        when(componentService.findByAnalysisId(analysisId)).thenReturn(List.of(
                ComponentReadDto.builder().id(oldCompId).build()
        ));

        // Act
        service.saveControlStructure(emptyPayload);

        // Assert
        verify(interactionService, times(1)).deleteDirectlyByIds(List.of(oldInteractionId));
        verify(connectionService, times(1)).delete(oldConnId);
        verify(componentService, times(1)).delete(oldCompId);
    }

    @Test
    @DisplayName("When existing connection source or target code is not found > Throw an exception")
    void whenExistingConnectionSourceOrTargetCodeIsNotFoundThrowAnException() {
        UUID analysisId = UUID.randomUUID();
        UUID connId = UUID.randomUUID();

        // Connection is referencing an unexisting component "C.99"
        FacadeConnectionInsertDto invalidConnection = new FacadeConnectionInsertDto();
        invalidConnection.setId(connId);
        invalidConnection.setCode("Cn.01");
        invalidConnection.setSourceCode("C.99");
        invalidConnection.setTargetCode("C.01");
        invalidConnection.setStyle(SOLID);

        ControlStructureInsertDto payload = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .components(List.of())
                .connections(List.of(invalidConnection))
                .build();

        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(componentService.findByAnalysisId(analysisId)).thenReturn(List.of());

        assertThrows(Step2NotFoundException.class, () -> service.saveControlStructure(payload));
    }

    @Test
    @DisplayName("When father component is persisted in database and child is added in payload > Relate child to existing father successfully")
    void whenFatherPersistedAndChildInPayloadRelatesChildToFatherSuccessfully() {
        UUID analysisId = UUID.randomUUID();
        UUID fatherCompId = UUID.randomUUID();
        UUID childCompId = UUID.randomUUID();

        // Father already persisted in the Db
        FacadeComponentInsertDto existingFather = new FacadeComponentInsertDto();
        existingFather.setId(fatherCompId);
        existingFather.setCode("C.01");
        existingFather.setName("Controller 1");
        existingFather.setBorder(SOLID);
        existingFather.setIsVisible(true);
        existingFather.setType(CONTROLLER);

        // New child referencing the father "C.01"
        FacadeComponentInsertDto newChild = new FacadeComponentInsertDto();
        newChild.setCode("C.02");
        newChild.setName("Child 1");
        newChild.setType(CONTROLLED_PROCESS);
        newChild.setFatherCode("C.01");

        ControlStructureInsertDto payload = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .components(List.of(existingFather, newChild))
                .connections(List.of())
                .build();

        // Current Db state (Only father is persisted)
        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(componentService.findByAnalysisId(analysisId)).thenReturn(List.of(
                ComponentReadDto.builder()
                        .id(fatherCompId)
                        .code("C.01")
                        .name("Controller 1")
                        .border(SOLID)
                        .isVisible(true)
                        .type("Controller")
                        .build()
        ));

        // child insert mock return
        ComponentReadDto childRead = ComponentReadDto.builder().id(childCompId).code("C.02").build();
        when(componentService.insertAfterAnalysisValidation(argThat(dto -> dto != null && "C.02".equals(dto.getCode())))).thenReturn(childRead);

        // Act
        service.saveControlStructure(payload);

        // Assert
        verify(componentService).update(eq(childCompId), argThat(dto ->
                dto != null
                        && fatherCompId.equals(dto.getFatherId())
                        && "C.02".equals(dto.getCode())
        ));
        verify(componentService).insertAfterAnalysisValidation(argThat(dto ->
                dto != null
                        && "C.02".equals(dto.getCode())
                        && "Child 1".equals(dto.getName())
                        && analysisId.equals(dto.getAnalysisId())
        ));
        verify(componentService, never()).update(eq(fatherCompId), any(ComponentUpdateDto.class));
        verify(componentService, never()).delete(any());
    }

    @Test
    @DisplayName("When two components are persisted in database > Relate one as father of the other on update successfully")
    void whenTwoComponentsPersistedRelatesFatherAndChildOnUpdateSuccessfully() {
        UUID analysisId = UUID.randomUUID();
        UUID fatherCompId = UUID.randomUUID();
        UUID childCompId = UUID.randomUUID();

        // Father already in the Db
        FacadeComponentInsertDto existingFather = new FacadeComponentInsertDto();
        existingFather.setId(fatherCompId);
        existingFather.setCode("C.01");
        existingFather.setName("Main Controller");
        existingFather.setType(CONTROLLER);

        // Child persisted, updated to reference the father
        FacadeComponentInsertDto existingChild = new FacadeComponentInsertDto();
        existingChild.setId(childCompId);
        existingChild.setCode("C.02");
        existingChild.setName("Controlled process 1");
        existingChild.setType(CONTROLLED_PROCESS);
        existingChild.setFatherCode("C.01");

        ControlStructureInsertDto payload = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .components(List.of(existingFather, existingChild))
                .connections(List.of())
                .build();

        // Db mocks
        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(componentService.findByAnalysisId(analysisId)).thenReturn(List.of(
                ComponentReadDto.builder().id(fatherCompId).code("C.01").build(),
                ComponentReadDto.builder().id(childCompId).code("C.02").build()
        ));

        // Act
        service.saveControlStructure(payload);

        // Assert
        verify(componentService, times(1)).update(eq(fatherCompId), any(ComponentUpdateDto.class));
        verify(componentService, times(1)).update(eq(childCompId), argThat(dto ->
                dto != null && fatherCompId.equals(dto.getFatherId())
        ));
        verify(componentService, never()).insert(any());
        verify(componentService, never()).delete(any());
    }

    @Test
    @DisplayName("When father and child components are both new in payload > Insert both and relate child to new father successfully")
    void whenFatherAndChildInPayloadInsertsAndRelatesBothSuccessfully() {
        UUID analysisId = UUID.randomUUID();
        UUID generatedFatherId = UUID.randomUUID();
        UUID generatedChildId = UUID.randomUUID();

        // New Father
        FacadeComponentInsertDto newFather = new FacadeComponentInsertDto();
        newFather.setCode("C.01");
        newFather.setName("New Controller");
        newFather.setType(CONTROLLER);

        // New child
        FacadeComponentInsertDto newChild = new FacadeComponentInsertDto();
        newChild.setCode("C.02");
        newChild.setName("New Child");
        newChild.setType(CONTROLLED_PROCESS);
        newChild.setFatherCode("C.01");

        ControlStructureInsertDto payload = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .components(List.of(newFather, newChild))
                .connections(List.of())
                .build();

        // Empty Db
        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(componentService.findByAnalysisId(analysisId)).thenReturn(List.of());

        ComponentReadDto fatherRead = ComponentReadDto.builder().id(generatedFatherId).code("C.01").build();
        ComponentReadDto childRead = ComponentReadDto.builder().id(generatedChildId).code("C.02").build();

        when(componentService.insertAfterAnalysisValidation(argThat(dto -> dto != null && "C.01".equals(dto.getCode())))).thenReturn(fatherRead);
        when(componentService.insertAfterAnalysisValidation(argThat(dto -> dto != null && "C.02".equals(dto.getCode())))).thenReturn(childRead);

        // Act
        service.saveControlStructure(payload);

        // Assert
        verify(componentService).insertAfterAnalysisValidation(argThat(dto ->
                dto != null
                        && "C.01".equals(dto.getCode())
                        && "New Controller".equals(dto.getName())
                        && analysisId.equals(dto.getAnalysisId())
        ));
        verify(componentService).insertAfterAnalysisValidation(argThat(dto ->
                dto != null
                        && "C.02".equals(dto.getCode())
                        && "New Child".equals(dto.getName())
                        && analysisId.equals(dto.getAnalysisId())
        ));
        verify(componentService).update(eq(generatedChildId), argThat(dto ->
                dto != null
                        && generatedFatherId.equals(dto.getFatherId())
                        && "C.02".equals(dto.getCode())
        ));
        verify(componentService, never()).delete(any());
    }

    @Test
    @DisplayName("When child component is persisted and new father is added in payload > Insert father and update child with new father relationship successfully")
    void whenChildPersistedAndFatherInPayloadInsertsFatherAndUpdateChildSuccessfully() {
        UUID analysisId = UUID.randomUUID();
        UUID generatedFatherId = UUID.randomUUID();
        UUID existingChildId = UUID.randomUUID();

        // New father in the payload
        FacadeComponentInsertDto newFather = new FacadeComponentInsertDto();
        newFather.setCode("C.01");
        newFather.setName("New father controller");
        newFather.setType(CONTROLLER);

        // Persisted child
        FacadeComponentInsertDto existingChild = new FacadeComponentInsertDto();
        existingChild.setId(existingChildId);
        existingChild.setCode("C.02");
        existingChild.setName("Existing Actuator");
        existingChild.setType(CONTROLLED_PROCESS);
        existingChild.setFatherCode("C.01");

        ControlStructureInsertDto payload = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .components(List.of(newFather, existingChild))
                .connections(List.of())
                .build();

        // Db only contains child in the begining
        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(componentService.findByAnalysisId(analysisId)).thenReturn(List.of(
                ComponentReadDto.builder().id(existingChildId).code("C.02").build()
        ));

        ComponentReadDto fatherRead = ComponentReadDto.builder().id(generatedFatherId).code("C.01").build();
        when(componentService.insertAfterAnalysisValidation(argThat(dto -> dto != null && "C.01".equals(dto.getCode())))).thenReturn(fatherRead);

        // Act
        service.saveControlStructure(payload);

        // Assert
        verify(componentService, times(1)).insertAfterAnalysisValidation(argThat(dto -> dto != null && "C.01".equals(dto.getCode())));
        verify(componentService, times(1)).update(eq(existingChildId), argThat(dto ->
                dto != null && generatedFatherId.equals(dto.getFatherId())
        ));
        verify(componentService, never()).delete(any());
    }

    @Test
    @DisplayName("When an existing connection source is altered > update connection source successfully")
    void whenAConnectionSourceIsAlteredUpdateConnectionSuccessfully() {
        UUID analysisId = UUID.randomUUID();
        UUID connectionId = UUID.randomUUID();
        UUID oldSourceId = UUID.randomUUID();
        UUID newSourceId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();

        ComponentReadDto oldSourceComponentDto = ComponentReadDto.builder()
                .id(oldSourceId).code("C.01").border(SOLID).isVisible(true).type("Controller").build();

        ComponentReadDto newSourceComponentDto = ComponentReadDto.builder()
                .id(newSourceId).code("C.02").border(SOLID).isVisible(true).type("Controller").build();

        ComponentReadDto targetComponentDto = ComponentReadDto.builder()
                .id(targetId).code("C.03").border(SOLID).isVisible(true).type("Controlled_Process").build();

        FacadeComponentInsertDto newSourceComponentInsertDto = FacadeComponentInsertDto.builder()
                .id(newSourceId).code("C.02").border(SOLID).isVisible(true).type(CONTROLLER).build();

        FacadeComponentInsertDto targetComponentInsertDto = FacadeComponentInsertDto.builder()
                .id(targetId).code("C.03").border(SOLID).isVisible(true).type(CONTROLLED_PROCESS).build();

        FacadeConnectionInsertDto connectionInsertDto = FacadeConnectionInsertDto.builder()
                .id(connectionId)
                .code("Cn.01")
                .sourceCode("C.02")
                .targetCode("C.03")
                .build();

        ControlStructureInsertDto payload = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .components(List.of(newSourceComponentInsertDto, targetComponentInsertDto))
                .connections(List.of(connectionInsertDto))
                .build();

        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of());

        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of(
                ConnectionReadDto.builder()
                        .id(connectionId)
                        .code("Cn.01")
                        .source(oldSourceComponentDto)
                        .target(targetComponentDto)
                        .style(SOLID)
                        .interactions(List.of())
                        .build()
        ));

        when(componentService.findByAnalysisId(analysisId)).thenReturn(List.of(
                oldSourceComponentDto, newSourceComponentDto, targetComponentDto
        ));

        service.saveControlStructure(payload);

        verify(connectionService, times(1)).update(eq(connectionId), argThat(dto ->
                dto != null && newSourceId.equals(dto.getSourceId())
        ));
    }

    @Test
    @DisplayName("When an existing connection target is altered > update connection target successfully")
    void whenConnectionTargetIsAlteredShouldUpdateConnectionTargetSuccessfully() {
        // ARRANGE
        UUID analysisId = UUID.randomUUID();
        UUID connectionId = UUID.randomUUID();
        UUID sourceId = UUID.randomUUID();
        UUID oldTargetId = UUID.randomUUID();
        UUID newTargetId = UUID.randomUUID();

        // Db reading Dtos
        ComponentReadDto sourceComponentDto = ComponentReadDto.builder()
                .id(sourceId).code("C.01").border(SOLID).isVisible(true).type("Controller").build();

        ComponentReadDto oldTargetComponentDto = ComponentReadDto.builder()
                .id(oldTargetId).code("C.03").border(SOLID).isVisible(true).type("Controlled_Process").build();

        ComponentReadDto newTargetComponentDto = ComponentReadDto.builder()
                .id(newTargetId).code("C.04").border(SOLID).isVisible(true).type("Controlled_Process").build();

        // Payload
        FacadeComponentInsertDto sourceInsertDto = FacadeComponentInsertDto.builder()
                .id(sourceId).code("C.01").border(SOLID).isVisible(true).type(CONTROLLER).build();

        FacadeComponentInsertDto newTargetInsertDto = FacadeComponentInsertDto.builder()
                .id(newTargetId).code("C.04").border(SOLID).isVisible(true).type(CONTROLLED_PROCESS).build();

        FacadeConnectionInsertDto connectionInsertDto = FacadeConnectionInsertDto.builder()
                .id(connectionId)
                .code("Cn.01")
                .sourceCode("C.01")
                .targetCode("C.04") // Referencing new target
                .build();

        ControlStructureInsertDto payload = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .components(List.of(sourceInsertDto, newTargetInsertDto))
                .connections(List.of(connectionInsertDto))
                .build();

        // Db mock
        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of());

        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of(
                ConnectionReadDto.builder()
                        .id(connectionId)
                        .code("Cn.01")
                        .source(sourceComponentDto)
                        .target(oldTargetComponentDto) // Antigo destino era C.03
                        .style(SOLID)
                        .interactions(List.of())
                        .build()
        ));

        when(componentService.findByAnalysisId(analysisId)).thenReturn(List.of(
                sourceComponentDto, oldTargetComponentDto, newTargetComponentDto
        ));

        // ACT
        service.saveControlStructure(payload);

        // ASSERT
        verify(connectionService, times(1)).update(eq(connectionId), argThat(dto ->
                dto != null && newTargetId.equals(dto.getTargetId())
        ));
    }

    @Test
    @DisplayName("When component attributes are altered > update component successfully")
    void whenComponentAttributesAreAlteredShouldUpdateComponentSuccessfully() {
        // ARRANGE
        UUID analysisId = UUID.randomUUID();
        UUID componentId = UUID.randomUUID();

        // Db component
        ComponentReadDto existingComponentDto = ComponentReadDto.builder()
                .id(componentId)
                .code("C.01")
                .name("Driver")
                .border(SOLID)
                .isVisible(true)
                .type("Controller")
                .build();

        // Payload component with a different name
        FacadeComponentInsertDto updatedComponentInsertDto = FacadeComponentInsertDto.builder()
                .id(componentId)
                .code("C.01")
                .name("Main conductor")
                .border(DASHED)
                .isVisible(true)
                .type(CONTROLLER)
                .build();

        ControlStructureInsertDto payload = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .components(List.of(updatedComponentInsertDto))
                .connections(List.of())
                .build();

        // Db mocks
        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(componentService.findByAnalysisId(analysisId)).thenReturn(List.of(existingComponentDto));

        // ACT
        service.saveControlStructure(payload);

        // ASSERT
        // validates if component received new name and border style
        verify(componentService, times(1)).update(eq(componentId), argThat(dto ->
                dto != null
                        && "Main conductor".equals(dto.getName())
                        && DASHED.equals(dto.getBorder())
        ));
    }

    @Test
    @DisplayName("When connection style is altered > update connection style successfully")
    void whenConnectionStyleIsAlteredShouldUpdateConnectionStyleSuccessfully() {
        // ARRANGE
        UUID analysisId = UUID.randomUUID();
        UUID connectionId = UUID.randomUUID();
        UUID sourceId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();

        ComponentReadDto sourceComponentDto = ComponentReadDto.builder()
                .id(sourceId).code("C.01").border(SOLID).isVisible(true).type("Controller").build();

        ComponentReadDto targetComponentDto = ComponentReadDto.builder()
                .id(targetId).code("C.02").border(SOLID).isVisible(true).type("Controlled_Process").build();

        FacadeComponentInsertDto sourceInsertDto = FacadeComponentInsertDto.builder()
                .id(sourceId).code("C.01").border(SOLID).isVisible(true).type(CONTROLLER).build();

        FacadeComponentInsertDto targetInsertDto = FacadeComponentInsertDto.builder()
                .id(targetId).code("C.02").border(SOLID).isVisible(true).type(CONTROLLED_PROCESS).build();

        // Payload connection changed to Dashed style
        FacadeConnectionInsertDto connectionInsertDto = FacadeConnectionInsertDto.builder()
                .id(connectionId)
                .code("Cn.01")
                .sourceCode("C.01")
                .targetCode("C.02")
                .style(DASHED)
                .build();

        ControlStructureInsertDto payload = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .components(List.of(sourceInsertDto, targetInsertDto))
                .connections(List.of(connectionInsertDto))
                .build();

        // Db mocks
        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of(
                ConnectionReadDto.builder()
                        .id(connectionId)
                        .code("Cn.01")
                        .source(sourceComponentDto)
                        .target(targetComponentDto)
                        .style(SOLID)
                        .interactions(List.of())
                        .build()
        ));
        when(componentService.findByAnalysisId(analysisId)).thenReturn(List.of(sourceComponentDto, targetComponentDto));

        // ACT
        service.saveControlStructure(payload);

        // ASSERT
        verify(connectionService, times(1)).update(eq(connectionId), argThat(dto ->
                dto != null && DASHED.equals(dto.getStyle())
        ));
    }

    @Test
    @DisplayName("When a component is removed from payload > delete component from database successfully")
    void whenComponentIsRemovedFromPayloadShouldDeleteComponentSuccessfully() {
        // ARRANGE
        UUID analysisId = UUID.randomUUID();
        UUID comp1Id = UUID.randomUUID();
        UUID comp2Id = UUID.randomUUID();
        UUID comp3Id = UUID.randomUUID(); // Component to be removed

        // DB has three components
        ComponentReadDto comp1Dto = ComponentReadDto.builder()
                .id(comp1Id).code("C.01").border(SOLID).isVisible(true).type("Controller").build();

        ComponentReadDto comp2Dto = ComponentReadDto.builder()
                .id(comp2Id).code("C.02").border(SOLID).isVisible(true).type("Controlled_Process").build();

        ComponentReadDto comp3Dto = ComponentReadDto.builder()
                .id(comp3Id).code("C.03").border(SOLID).isVisible(true).type("Controlled_Process").build();

        // Payload (missing the "C.03")
        FacadeComponentInsertDto comp1InsertDto = FacadeComponentInsertDto.builder()
                .id(comp1Id).code("C.01").border(SOLID).isVisible(true).type(CONTROLLER).build();

        FacadeComponentInsertDto comp2InsertDto = FacadeComponentInsertDto.builder()
                .id(comp2Id).code("C.02").border(SOLID).isVisible(true).type(CONTROLLED_PROCESS).build();

        ControlStructureInsertDto payload = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .components(List.of(comp1InsertDto, comp2InsertDto))
                .connections(List.of())
                .build();

        // Db mocks
        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(componentService.findByAnalysisId(analysisId)).thenReturn(List.of(comp1Dto, comp2Dto, comp3Dto));

        // ACT
        service.saveControlStructure(payload);

        // ASSERT
        verify(componentService, times(1)).delete(comp3Id);
        verify(componentService, never()).delete(comp1Id);
        verify(componentService, never()).delete(comp2Id);
    }

    @Test
    @DisplayName("When a removed parent and child are ordered parent-first > request deletion only for the parent")
    void whenRemovedParentComesBeforeChildShouldOnlyRequestParentDeletion() {
        UUID analysisId = UUID.randomUUID();
        UUID parentId = UUID.randomUUID();
        UUID childId = UUID.randomUUID();

        ComponentReadDto parent = ComponentReadDto.builder()
                .id(parentId).code("C.01").border(SOLID).isVisible(true).type("Controller").build();
        ComponentReadDto child = ComponentReadDto.builder()
                .id(childId).code("C.02").father(parent).border(SOLID).isVisible(true)
                .type("Controlled_Process").build();

        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(componentService.findByAnalysisId(analysisId)).thenReturn(List.of(parent, child));
        when(componentService.getComponentChildren(parentId)).thenReturn(List.of(child));

        ControlStructureInsertDto payload = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .components(List.of())
                .connections(List.of())
                .build();

        service.saveControlStructure(payload);

        verify(componentService, times(1)).delete(parentId);
        verify(componentService, never()).delete(childId);
    }

    @Test
    @DisplayName("When a removed parent and child are ordered child-first > request deletion once for each")
    void whenRemovedChildComesBeforeParentShouldRequestEachDeletionOnce() {
        UUID analysisId = UUID.randomUUID();
        UUID parentId = UUID.randomUUID();
        UUID childId = UUID.randomUUID();

        ComponentReadDto parent = ComponentReadDto.builder()
                .id(parentId).code("C.02").border(SOLID).isVisible(true).type("Controller").build();
        ComponentReadDto child = ComponentReadDto.builder()
                .id(childId).code("C.01").father(parent).border(SOLID).isVisible(true)
                .type("Controlled_Process").build();

        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(componentService.findByAnalysisId(analysisId)).thenReturn(List.of(child, parent));
        when(componentService.getComponentChildren(childId)).thenReturn(List.of());
        when(componentService.getComponentChildren(parentId)).thenReturn(List.of(child));

        ControlStructureInsertDto payload = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .components(List.of())
                .connections(List.of())
                .build();

        service.saveControlStructure(payload);

        verify(componentService, times(1)).delete(childId);
        verify(componentService, times(1)).delete(parentId);
    }

    @Test
    @DisplayName("When a connection is removed from payload > delete connection from database successfully")
    void whenConnectionIsRemovedFromPayloadShouldDeleteConnectionSuccessfully() {
        // ARRANGE
        UUID analysisId = UUID.randomUUID();
        UUID sourceId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        UUID conn1Id = UUID.randomUUID();
        UUID conn2Id = UUID.randomUUID(); // Connection to be removed

        ComponentReadDto sourceDto = ComponentReadDto.builder()
                .id(sourceId).code("C.01").border(SOLID).isVisible(true).type("Controller").build();

        ComponentReadDto targetDto = ComponentReadDto.builder()
                .id(targetId).code("C.02").border(SOLID).isVisible(true).type("Controlled_Process").build();

        FacadeComponentInsertDto sourceInsertDto = FacadeComponentInsertDto.builder()
                .id(sourceId).code("C.01").border(SOLID).isVisible(true).type(CONTROLLER).build();

        FacadeComponentInsertDto targetInsertDto = FacadeComponentInsertDto.builder()
                .id(targetId).code("C.02").border(SOLID).isVisible(true).type(CONTROLLED_PROCESS).build();

        // Payload missing the connection to be removed
        FacadeConnectionInsertDto conn1InsertDto = FacadeConnectionInsertDto.builder()
                .id(conn1Id)
                .code("Cn.01")
                .sourceCode("C.01")
                .targetCode("C.02")
                .style(SOLID)
                .build();

        ControlStructureInsertDto payload = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .components(List.of(sourceInsertDto, targetInsertDto))
                .connections(List.of(conn1InsertDto))
                .build();

        // Db mocks
        ConnectionReadDto conn1ReadDto = ConnectionReadDto.builder()
                .id(conn1Id).code("Cn.01").source(sourceDto).target(targetDto).style(SOLID).interactions(List.of()).build();

        ConnectionReadDto conn2ReadDto = ConnectionReadDto.builder()
                .id(conn2Id).code("Cn.02").source(sourceDto).target(targetDto).style(SOLID).interactions(List.of()).build();

        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of(conn1ReadDto, conn2ReadDto));
        when(componentService.findByAnalysisId(analysisId)).thenReturn(List.of(sourceDto, targetDto));

        // ACT
        service.saveControlStructure(payload);

        // ASSERT
        verify(connectionService, times(1)).delete(conn2Id);
        verify(connectionService, never()).delete(conn1Id);
    }

    @Test
    @DisplayName("When an interaction is removed from a connection > delete interaction from database successfully")
    void whenInteractionIsRemovedFromConnectionShouldDeleteInteractionSuccessfully() {
        // ARRANGE
        UUID analysisId = UUID.randomUUID();
        UUID sourceId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        UUID connId = UUID.randomUUID();
        UUID interactionId = UUID.randomUUID(); // Interaction to be deleted

        ComponentReadDto sourceDto = ComponentReadDto.builder()
                .id(sourceId).code("C.01").border(SOLID).isVisible(true).type("Controller").build();

        ComponentReadDto targetDto = ComponentReadDto.builder()
                .id(targetId).code("C.02").border(SOLID).isVisible(true).type("Controlled_Process").build();

        FacadeComponentInsertDto sourceInsertDto = FacadeComponentInsertDto.builder()
                .id(sourceId).code("C.01").border(SOLID).isVisible(true).type(CONTROLLER).build();

        FacadeComponentInsertDto targetInsertDto = FacadeComponentInsertDto.builder()
                .id(targetId).code("C.02").border(SOLID).isVisible(true).type(CONTROLLED_PROCESS).build();

        // Payload
        FacadeConnectionInsertDto connectionInsertDto = FacadeConnectionInsertDto.builder()
                .id(connId)
                .code("Cn.01")
                .sourceCode("C.01")
                .targetCode("C.02")
                .style(SOLID)
                .interactions(List.of()) // Lista limpa
                .build();

        ControlStructureInsertDto payload = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .components(List.of(sourceInsertDto, targetInsertDto))
                .connections(List.of(connectionInsertDto))
                .build();

        // Db mocks
        InteractionReadDto interactionReadDto = InteractionReadDto.builder()
                .id(interactionId)
                .code("IN.01")
                .build();

        ConnectionReadDto connectionReadDto = ConnectionReadDto.builder()
                .id(connId)
                .code("Cn.01")
                .source(sourceDto)
                .target(targetDto)
                .style(SOLID)
                .interactions(List.of(interactionReadDto))
                .build();

        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of(interactionReadDto));
        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of(connectionReadDto));
        when(componentService.findByAnalysisId(analysisId)).thenReturn(List.of(sourceDto, targetDto));

        // ACT
        service.saveControlStructure(payload);

        // ASSERT
        verify(interactionService, times(1)).deleteDirectlyByIds(List.of(interactionId));
    }

    @Test
    @DisplayName("When a father is deleted but the child is sent in the payload without the " +
            "relationship > delete father and keep child successfully")
    void whenFatherIsDeletedButChildIsSentWithoutFatherShouldDeleteFatherAndKeepChild() {
        UUID analysisId = UUID.randomUUID();
        UUID fatherId = UUID.randomUUID();
        UUID childId = UUID.randomUUID();

        // Insert Dto mock
        FacadeComponentInsertDto childInsertDto = FacadeComponentInsertDto.builder()
                .id(childId)
                .name("Child Component")
                .code("C.02")
                .isVisible(true)
                .fatherCode(null)
                .border(SOLID)
                .type(CONTROLLED_PROCESS)
                .build();

        // Db mocks
        ComponentReadDto fatherReadDto = ComponentReadDto.builder()
                .id(fatherId)
                .name("Parent Component")
                .code("C.01")
                .isVisible(true)
                .father(null)
                .border(SOLID)
                .type("Controlled_Process")
                .responsibilities(null)
                .variables(null).build();

        ComponentReadDto childReadDto = ComponentReadDto.builder()
                .id(childId)
                .name("Child Component")
                .code("C.02")
                .isVisible(true)
                .father(fatherReadDto)
                .border(SOLID)
                .type("Controlled_Process")
                .responsibilities(null)
                .variables(null)
                .build();


        when(componentService.findByAnalysisId(analysisId)).thenReturn(List.of(fatherReadDto, childReadDto));
        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of());

        ControlStructureInsertDto payload = ControlStructureInsertDto.builder().analysisId(analysisId).components(List.of(childInsertDto)).connections(List.of()).build();

        service.saveControlStructure(payload);

        verify(componentService, times(1)).delete(fatherId);
        verify(componentService, never()).delete(childId);
        verify(componentService, times(1)).update(eq(childId), argThat(dto ->
                dto != null && dto.getCode().equals("C.02") && dto.getFatherId() == null));

    }

    @Test
    @DisplayName("When a Component is added in the payload being the new target to a connection " +
            "> persist the connection with the new target id")
    void whenAComponentIsAddedBeingTheNewTargetToPersistedConnectionShouldUpdateTheConnectionCorrectly() {
        UUID analysisId = UUID.randomUUID();
        UUID aId = UUID.randomUUID();
        UUID bId = UUID.randomUUID();
        UUID connId = UUID.randomUUID();

        ComponentReadDto dbComponentA = ComponentReadDto.builder()
                .id(aId)
                .name("Component A")
                .code("C.A")
                .type("Controller")
                .build();

        FacadeComponentInsertDto payloadComponentA = FacadeComponentInsertDto.builder()
                .id(aId)
                .name("Component A")
                .code("C.A")
                .type(CONTROLLER)
                .build();

        ComponentReadDto dbComponentB = ComponentReadDto.builder()
                .id(bId)
                .name("Component B")
                .code("C.B")
                .type("Controller")
                .build();

        FacadeComponentInsertDto payloadComponentB = FacadeComponentInsertDto.builder()
                .id(bId)
                .name("Component B")
                .code("C.B")
                .type(CONTROLLER)
                .build();

        FacadeComponentInsertDto payloadComponentC = FacadeComponentInsertDto.builder()
                .id(null)
                .name("Component C")
                .code("C.C")
                .type(CONTROLLER)
                .build();

        ConnectionReadDto dbConnection = ConnectionReadDto.builder()
                .id(connId)
                .code("Cn.AB")
                .source(dbComponentA)
                .target(dbComponentB)
                .build();

        FacadeConnectionInsertDto newTargetConnection = FacadeConnectionInsertDto.builder()
                .id(connId)
                .code("Cn.AC")
                .sourceCode("C.A")
                .targetCode("C.C")
                .build();

        ControlStructureInsertDto payload = ControlStructureInsertDto.builder().analysisId(analysisId)
                .components(List.of(payloadComponentA, payloadComponentB, payloadComponentC))
                .connections(List.of(newTargetConnection))
                .build();

        UUID cId = UUID.randomUUID();
        ComponentReadDto dbComponentC = ComponentReadDto.builder()
                .id(cId)
                .name("Component C")
                .code("C.C")
                .type("Controller")
                .build();

        when(componentService.findByAnalysisId(analysisId)).thenReturn(List.of(dbComponentA, dbComponentB));
        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of(dbConnection));
        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(componentService.insertAfterAnalysisValidation(argThat(dto -> dto != null && "C.C".equals(dto.getCode())))).thenReturn(dbComponentC);

        service.saveControlStructure(payload);

        verify(componentService, times(1))
                .insertAfterAnalysisValidation(argThat(dto -> dto != null && "C.C".equals(dto.getCode())));
        verify(connectionService).update(eq(connId), argThat(dto -> dto != null && "Cn.AC".equals(dto.getCode())));
    }

    @Test
    @DisplayName("When Environment flag is true in the dto and it's not " +
            "present in the data base> Persist Environment Succesfully")
    void whenAddingNotPersistedEnvironmentShouldInsertEnvironmentSuccessfully() {
        UUID analysisId = UUID.randomUUID();
        UUID environmentId = UUID.randomUUID();

        ControlStructureInsertDto dto = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .environmentIncluded(true)
                .components(List.of())
                .connections(List.of())
                .build();

        EnvironmentReadDto persistedEnvironment = EnvironmentReadDto.builder()
                .id(environmentId)
                .border(SOLID)
                .code("Env")
                .name("Environment")
                .isVisible(true)
                .variables(null)
                .build();


        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(componentService.findByAnalysisId(analysisId)).thenReturn(List.of());

        when(environmentService.insert(analysisId)).thenReturn(persistedEnvironment);

        service.saveControlStructure(dto);

        verify(environmentService).insert(eq(analysisId));
        verify(componentService, never())
                .insertAfterAnalysisValidation(any(ComponentInsertDto.class));
        verify(componentService, never())
                .update(any(UUID.class), any(ComponentUpdateDto.class));
        verify(componentService, never()).delete(any(UUID.class));
    }

    @Test
    @DisplayName("When EnvironmentIncluded equals true and already persisted > Keep it without reinserting")
    void whenKeepingPersistedEnvironmentShouldNotInsertOrDeleteIt() {
        UUID analysisId = UUID.randomUUID();
        UUID environmentId = UUID.randomUUID();

        ControlStructureInsertDto dto = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .environmentIncluded(true)
                .components(List.of())
                .connections(List.of())
                .build();

        EnvironmentReadDto persistedEnvironment = EnvironmentReadDto.builder()
                .id(environmentId)
                .code("Env")
                .name("Environment")
                .border(SOLID)
                .isVisible(true)
                .build();

        ComponentReadDto environmentComponent = ComponentReadDto.builder()
                .id(environmentId)
                .code("Env")
                .name("Environment")
                .type("Environment")
                .border(SOLID)
                .isVisible(true)
                .build();

        when(componentService.findByAnalysisId(analysisId))
                .thenReturn(List.of(environmentComponent));
        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(environmentService.findByAnalysisId(analysisId)).thenReturn(persistedEnvironment);

        service.saveControlStructure(dto);

        verify(environmentService).findByAnalysisId(analysisId);
        verify(environmentService, never()).insert(any(UUID.class));
        verify(environmentService, never()).delete(any(UUID.class));
        verify(componentService, never()).delete(environmentId);
    }

    @Test
    @DisplayName("When a new connection references a persisted Environment > Resolve its id")
    void whenAddingConnectionToPersistedEnvironmentShouldResolveEnvironmentId() {
        UUID analysisId = UUID.randomUUID();
        UUID environmentId = UUID.randomUUID();
        UUID componentId = UUID.randomUUID();
        UUID connectionId = UUID.randomUUID();

        ControlStructureInsertDto dto = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .environmentIncluded(true)
                .components(List.of(FacadeComponentInsertDto.builder()
                        .id(componentId)
                        .code("C.01")
                        .name("Controller")
                        .type(CONTROLLER)
                        .build()))
                .connections(List.of(FacadeConnectionInsertDto.builder()
                        .code("Cn.01")
                        .sourceCode("Env")
                        .targetCode("C.01")
                        .interactions(List.of())
                        .build()))
                .build();

        EnvironmentReadDto persistedEnvironment = EnvironmentReadDto.builder()
                .id(environmentId)
                .code("Env")
                .name("Environment")
                .build();
        ComponentReadDto dbComponent = ComponentReadDto.builder()
                .id(componentId)
                .code("C.01")
                .name("Controller")
                .type("Controller")
                .build();
        ConnectionReadDto savedConnection = ConnectionReadDto.builder()
                .id(connectionId)
                .code("Cn.01")
                .source(ComponentReadDto.builder()
                        .id(environmentId)
                        .code("Env")
                        .name("Environment")
                        .type("Environment")
                        .build())
                .target(dbComponent)
                .build();

        when(componentService.findByAnalysisId(analysisId)).thenReturn(List.of(dbComponent));
        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(environmentService.findByAnalysisId(analysisId)).thenReturn(persistedEnvironment);
        when(connectionService.insertAfterAnalysisValidation(any(ConnectionInsertDto.class)))
                .thenReturn(savedConnection);

        service.saveControlStructure(dto);

        verify(connectionService).insertAfterAnalysisValidation(argThat(insertDto ->
                environmentId.equals(insertDto.getSourceId())
                        && componentId.equals(insertDto.getTargetId())));
        verify(environmentService, never()).insert(any(UUID.class));
        verify(componentService, never()).delete(environmentId);
    }

    @Test
    @DisplayName("When removing a persisted Environment > Delete its connections before the Environment")
    void whenRemovingPersistedEnvironmentShouldDeleteConnectionsBeforeEnvironment() {
        UUID analysisId = UUID.randomUUID();
        UUID environmentId = UUID.randomUUID();
        UUID componentId = UUID.randomUUID();
        UUID connectionId = UUID.randomUUID();

        ControlStructureInsertDto dto = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .environmentIncluded(false)
                .components(List.of(FacadeComponentInsertDto.builder()
                        .id(componentId)
                        .code("C.01")
                        .name("Controller")
                        .type(CONTROLLER)
                        .build()))
                .connections(List.of())
                .build();

        EnvironmentReadDto persistedEnvironment = EnvironmentReadDto.builder()
                .id(environmentId)
                .code("Env")
                .name("Environment")
                .build();
        ComponentReadDto environmentComponent = ComponentReadDto.builder()
                .id(environmentId)
                .code("Env")
                .name("Environment")
                .type("Environment")
                .build();
        ComponentReadDto dbComponent = ComponentReadDto.builder()
                .id(componentId)
                .code("C.01")
                .name("Controller")
                .type("Controller")
                .build();
        ConnectionReadDto environmentConnection = ConnectionReadDto.builder()
                .id(connectionId)
                .code("Cn.01")
                .source(environmentComponent)
                .target(dbComponent)
                .interactions(List.of())
                .build();

        when(componentService.findByAnalysisId(analysisId))
                .thenReturn(List.of(environmentComponent, dbComponent));
        when(connectionService.findByAnalysisId(analysisId))
                .thenReturn(List.of(environmentConnection));
        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(environmentService.findByAnalysisId(analysisId)).thenReturn(persistedEnvironment);

        service.saveControlStructure(dto);

        InOrder inOrder = inOrder(connectionService, environmentService);
        inOrder.verify(connectionService).delete(connectionId);
        inOrder.verify(environmentService).delete(environmentId);
        verify(componentService, never()).delete(environmentId);
    }

    @Test
    @DisplayName("When Environment is excluded and persisted > Delete it")
    void whenExcludingPersistedEnvironmentShouldDeleteIt() {
        UUID analysisId = UUID.randomUUID();
        UUID environmentId = UUID.randomUUID();

        ControlStructureInsertDto dto = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .environmentIncluded(false)
                .components(List.of())
                .connections(List.of())
                .build();

        EnvironmentReadDto persistedEnvironment = EnvironmentReadDto.builder()
                .id(environmentId)
                .code("Env")
                .name("Environment")
                .build();
        ComponentReadDto environmentComponent = ComponentReadDto.builder()
                .id(environmentId)
                .code("Env")
                .name("Environment")
                .type("Environment")
                .build();

        when(componentService.findByAnalysisId(analysisId)).thenReturn(List.of(environmentComponent));
        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(environmentService.findByAnalysisId(analysisId)).thenReturn(persistedEnvironment);

        service.saveControlStructure(dto);

        verify(environmentService).findByAnalysisId(analysisId);
        verify(environmentService).delete(environmentId);
        verify(environmentService, never()).insert(any(UUID.class));
        verify(componentService, never()).delete(any(UUID.class));
    }

    @Test
    @DisplayName("When Environment is excluded and not persisted > Do not insert or delete it")
    void whenExcludingEnvironmentThatIsNotPersistedShouldNotInsertOrDeleteIt() {
        UUID analysisId = UUID.randomUUID();

        ControlStructureInsertDto dto = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .environmentIncluded(false)
                .components(List.of())
                .connections(List.of())
                .build();

        when(componentService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(environmentService.findByAnalysisId(analysisId)).thenReturn(null);

        service.saveControlStructure(dto);

        verify(environmentService).findByAnalysisId(analysisId);
        verify(environmentService, never()).insert(any(UUID.class));
        verify(environmentService, never()).delete(any(UUID.class));
        verify(componentService, never()).delete(any(UUID.class));
    }

    @Test
    @DisplayName("When saving a new structure > Return the canonical persisted structure")
    void whenSavingNewStructureShouldReturnCanonicalPersistedStructure() {
        UUID analysisId = UUID.randomUUID();
        UUID sourceId = UUID.randomUUID();
        UUID targetId = UUID.randomUUID();
        UUID connectionId = UUID.randomUUID();
        UUID interactionId = UUID.randomUUID();

        FacadeComponentInsertDto sourceInsert = FacadeComponentInsertDto.builder()
                .name("Controller")
                .code("C.01")
                .isVisible(true)
                .border(SOLID)
                .type(CONTROLLER)
                .build();
        FacadeComponentInsertDto targetInsert = FacadeComponentInsertDto.builder()
                .name("Process")
                .code("C.02")
                .isVisible(true)
                .border(SOLID)
                .type(CONTROLLED_PROCESS)
                .build();
        FacadeInteractionInsertDto interactionInsert = new FacadeInteractionInsertDto();
        interactionInsert.setName("Start");
        interactionInsert.setCode("I.01");
        interactionInsert.setInteractionType(CONTROL_ACTION);
        FacadeConnectionInsertDto connectionInsert = FacadeConnectionInsertDto.builder()
                .code("Cn.01")
                .sourceCode("C.01")
                .targetCode("C.02")
                .style(SOLID)
                .interactions(List.of(interactionInsert))
                .build();
        ControlStructureInsertDto payload = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .environmentIncluded(false)
                .components(List.of(sourceInsert, targetInsert))
                .connections(List.of(connectionInsert))
                .build();

        ComponentReadDto source = ComponentReadDto.builder()
                .id(sourceId)
                .name("Controller")
                .code("C.01")
                .isVisible(true)
                .border(SOLID)
                .type("Controller")
                .build();
        ComponentReadDto target = ComponentReadDto.builder()
                .id(targetId)
                .name("Process")
                .code("C.02")
                .isVisible(true)
                .border(SOLID)
                .type("Controlled_Process")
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

        when(componentService.findByAnalysisId(analysisId))
                .thenReturn(List.of(source, target));
        when(connectionService.findByAnalysisId(analysisId))
                .thenReturn(List.of(connection));
        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(environmentService.findByAnalysisId(analysisId)).thenReturn(null);
        when(componentService.insertAfterAnalysisValidation(any()))
                .thenReturn(source, target);
        when(connectionService.insertAfterAnalysisValidation(any())).thenReturn(connection);
        when(interactionService.insert(any())).thenReturn(interaction);

        ControlStructureReadDto result = service.saveControlStructure(payload);

        assertEquals(analysisId, result.getAnalysisId());
        assertEquals(List.of(source, target), result.getComponents());
        assertEquals(List.of(connection), result.getConnections());
        assertEquals(sourceId, result.getComponents().get(0).getId());
        assertEquals(targetId, result.getComponents().get(1).getId());
        assertEquals(connectionId, result.getConnections().getFirst().getId());
        assertEquals(interactionId, result.getConnections().getFirst()
                .getInteractions().getFirst().getId());

        InOrder inOrder = inOrder(componentService, connectionService, interactionService);
        inOrder.verify(componentService).findByAnalysisId(analysisId);
        inOrder.verify(connectionService).findByAnalysisId(analysisId);
        inOrder.verify(interactionService).findByAnalysisId(analysisId);
        inOrder.verify(componentService, times(2)).insertAfterAnalysisValidation(any());
        inOrder.verify(connectionService).insertAfterAnalysisValidation(any());
        inOrder.verify(interactionService).insert(any());
        inOrder.verify(componentService).findByAnalysisId(analysisId);
        inOrder.verify(connectionService).findByAnalysisId(analysisId);
    }

    @Test
    void filtersStaleLayoutReferencesFromPutResponseAfterDomainEntitiesAreRemoved() {
        UUID analysisId = UUID.randomUUID();
        UUID removedComponentId = UUID.randomUUID();
        UUID removedConnectionId = UUID.randomUUID();
        UUID removedInteractionId = UUID.randomUUID();

        ComponentReadDto removedComponent = ComponentReadDto.builder()
                .id(removedComponentId)
                .code("C.01")
                .build();
        ConnectionReadDto removedConnection = ConnectionReadDto.builder()
                .id(removedConnectionId)
                .code("Cn.01")
                .build();
        InteractionReadDto removedInteraction = InteractionReadDto.builder()
                .id(removedInteractionId)
                .code("I.01")
                .build();
        ComponentLayout componentLayout = new ComponentLayout();
        componentLayout.setComponentId(removedComponentId);
        ConnectionLayout connectionLayout = new ConnectionLayout(removedConnectionId, null, null);
        InteractionLayout interactionLayout =
                new InteractionLayout(removedInteractionId, 0.5, null);
        LayoutDocumentReadDto storedLayout = LayoutDocumentReadDto.builder()
                .schemaVersion(1)
                .componentLayouts(List.of(componentLayout))
                .connectionLayouts(List.of(connectionLayout))
                .interactionLayouts(List.of(interactionLayout))
                .build();

        when(componentService.findByAnalysisId(analysisId))
                .thenReturn(List.of(removedComponent), List.of());
        when(connectionService.findByAnalysisId(analysisId))
                .thenReturn(List.of(removedConnection), List.of());
        when(interactionService.findByAnalysisId(analysisId))
                .thenReturn(List.of(removedInteraction), List.of());
        when(controlStructureLayoutService.findByAnalysisId(analysisId)).thenReturn(storedLayout);

        ControlStructureReadDto result = service.saveControlStructure(
                ControlStructureInsertDto.builder()
                        .analysisId(analysisId)
                        .components(List.of())
                        .connections(List.of())
                        .build());

        assertNotNull(result.getLayout());
        assertTrue(result.getComponents().isEmpty());
        assertTrue(result.getConnections().isEmpty());
        assertTrue(result.getLayout().getComponentLayouts().isEmpty());
        assertTrue(result.getLayout().getConnectionLayouts().isEmpty());
        assertTrue(result.getLayout().getInteractionLayouts().isEmpty());
    }

    @Test
    void rejectsLayoutReferencesToComponentsOutsideTheAnalysis() {
        ComponentLayoutInsertDto componentLayout = new ComponentLayoutInsertDto();
        componentLayout.setComponentId(UUID.randomUUID());
        componentLayout.setPosition(new Position(0.0, 0.0));
        componentLayout.setDimensions(new Dimensions(100.0, 50.0));

        assertInvalidLayout(new LayoutDocumentInsertDto(
                1, List.of(componentLayout), List.of(), List.of()));
    }

    @Test
    void rejectsLayoutReferencesToConnectionsOutsideTheAnalysis() {
        ConnectionLayoutInsertDto connectionLayout = new ConnectionLayoutInsertDto();
        connectionLayout.setConnectionId(UUID.randomUUID());
        connectionLayout.setSourceAnchor(new AnchorInsertDto(LayoutAnchorSide.top, 0.5));
        connectionLayout.setTargetAnchor(new AnchorInsertDto(LayoutAnchorSide.bottom, 0.5));

        assertInvalidLayout(new LayoutDocumentInsertDto(
                1, List.of(), List.of(connectionLayout), List.of()));
    }

    @Test
    void rejectsLayoutReferencesToInteractionsOutsideTheAnalysis() {
        InteractionLayoutInsertDto interactionLayout = new InteractionLayoutInsertDto();
        interactionLayout.setInteractionId(UUID.randomUUID());
        interactionLayout.setDistance(0.5);
        interactionLayout.setLayoutOffset(new Position(0.0, 0.0));

        assertInvalidLayout(new LayoutDocumentInsertDto(
                1, List.of(), List.of(), List.of(interactionLayout)));
    }

    @Test
    void rejectsLayoutReferencesToUnknownCanvasIds() {
        ComponentLayoutInsertDto componentLayout = new ComponentLayoutInsertDto();
        componentLayout.setCanvasId(UUID.randomUUID());
        componentLayout.setPosition(new Position(0.0, 0.0));
        componentLayout.setDimensions(new Dimensions(100.0, 50.0));

        assertInvalidLayout(new LayoutDocumentInsertDto(
                1, List.of(componentLayout), List.of(), List.of()));
    }

    @Test
    void rejectsLayoutReferencesWithoutExactlyOneIdentifier() {
        ComponentLayoutInsertDto componentLayout = new ComponentLayoutInsertDto();
        componentLayout.setComponentId(UUID.randomUUID());
        componentLayout.setCanvasId(UUID.randomUUID());
        componentLayout.setPosition(new Position(0.0, 0.0));
        componentLayout.setDimensions(new Dimensions(100.0, 50.0));

        assertInvalidLayout(new LayoutDocumentInsertDto(
                1, List.of(componentLayout), List.of(), List.of()));

        ComponentLayoutInsertDto missingIdentifier = new ComponentLayoutInsertDto();
        missingIdentifier.setPosition(new Position(0.0, 0.0));
        missingIdentifier.setDimensions(new Dimensions(100.0, 50.0));
        assertInvalidLayout(new LayoutDocumentInsertDto(
                1, List.of(missingIdentifier), List.of(), List.of()));
    }

    @Test
    void rejectsUnsupportedLayoutSchemaBeforeReadingDomainState() {
        UUID analysisId = UUID.randomUUID();
        ControlStructureInsertDto payload = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .components(List.of())
                .connections(List.of())
                .layout(new LayoutDocumentInsertDto(2, List.of(), List.of(), List.of()))
                .build();

        assertThrows(Step2InvalidLayoutException.class,
                () -> service.saveControlStructure(payload));
        verify(componentService, never()).findByAnalysisId(any());
        verify(connectionService, never()).findByAnalysisId(any());
        verify(interactionService, never()).findByAnalysisId(any());
    }

    @Test
    void resolvesCanvasIdsForNewComponentsConnectionsAndInteractionsBeforeSavingLayout() {
        UUID analysisId = UUID.randomUUID();
        UUID componentCanvasId = UUID.randomUUID();
        UUID connectionCanvasId = UUID.randomUUID();
        UUID interactionCanvasId = UUID.randomUUID();
        UUID componentId = UUID.randomUUID();
        UUID connectionId = UUID.randomUUID();
        UUID interactionId = UUID.randomUUID();
        ComponentReadDto component = ComponentReadDto.builder()
                .id(componentId)
                .name("Controller")
                .code("C.01")
                .type("Controller")
                .border(SOLID)
                .isVisible(true)
                .build();
        ComponentReadDto process = ComponentReadDto.builder()
                .id(UUID.randomUUID())
                .name("Process")
                .code("P.01")
                .type("Controlled_Process")
                .border(SOLID)
                .isVisible(true)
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
                .source(component)
                .target(process)
                .style(SOLID)
                .interactions(List.of(interaction))
                .build();

        FacadeComponentInsertDto componentInsert = FacadeComponentInsertDto.builder()
                .canvasId(componentCanvasId)
                .name("Controller")
                .code("C.01")
                .isVisible(true)
                .border(SOLID)
                .type(CONTROLLER)
                .build();
        FacadeComponentInsertDto processInsert = FacadeComponentInsertDto.builder()
                .canvasId(UUID.randomUUID())
                .name("Process")
                .code("P.01")
                .isVisible(true)
                .border(SOLID)
                .type(CONTROLLED_PROCESS)
                .build();
        FacadeInteractionInsertDto interactionInsert = new FacadeInteractionInsertDto();
        interactionInsert.setCanvasId(interactionCanvasId);
        interactionInsert.setName("Start");
        interactionInsert.setCode("I.01");
        interactionInsert.setInteractionType(CONTROL_ACTION);
        FacadeConnectionInsertDto connectionInsert = FacadeConnectionInsertDto.builder()
                .canvasId(connectionCanvasId)
                .code("Cn.01")
                .sourceCode("C.01")
                .targetCode("P.01")
                .style(SOLID)
                .interactions(List.of(interactionInsert))
                .build();

        ComponentLayoutInsertDto componentLayout = new ComponentLayoutInsertDto();
        componentLayout.setCanvasId(componentCanvasId);
        componentLayout.setPosition(new Position(120.0, 240.0));
        componentLayout.setDimensions(new Dimensions(280.0, 140.0));
        ConnectionLayoutInsertDto connectionLayout = new ConnectionLayoutInsertDto();
        connectionLayout.setCanvasId(connectionCanvasId);
        connectionLayout.setSourceAnchor(new AnchorInsertDto(LayoutAnchorSide.top, 0.5));
        connectionLayout.setTargetAnchor(new AnchorInsertDto(LayoutAnchorSide.bottom, 0.5));
        InteractionLayoutInsertDto interactionLayout = new InteractionLayoutInsertDto();
        interactionLayout.setCanvasId(interactionCanvasId);
        interactionLayout.setDistance(0.5);
        interactionLayout.setLayoutOffset(new Position(8.0, -6.0));
        LayoutDocumentInsertDto layout = new LayoutDocumentInsertDto(
                1,
                List.of(componentLayout),
                List.of(connectionLayout),
                List.of(interactionLayout));

        ControlStructureInsertDto payload = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .environmentIncluded(false)
                .components(List.of(componentInsert, processInsert))
                .connections(List.of(connectionInsert))
                .layout(layout)
                .build();

        when(componentService.findByAnalysisId(analysisId))
                .thenReturn(List.of(), List.of(component, process));
        when(connectionService.findByAnalysisId(analysisId))
                .thenReturn(List.of(), List.of(connection));
        when(interactionService.findByAnalysisId(analysisId))
                .thenReturn(List.of(), List.of(interaction));
        when(environmentService.findByAnalysisId(analysisId)).thenReturn(null);
        when(componentService.insertAfterAnalysisValidation(any()))
                .thenReturn(component, process);
        when(connectionService.insertAfterAnalysisValidation(any())).thenReturn(connection);
        when(interactionService.insert(any())).thenReturn(interaction);

        service.saveControlStructure(payload);

        verify(controlStructureLayoutService).save(eq(analysisId), argThat(savedLayout ->
                savedLayout.getComponentLayouts().getFirst().getComponentId().equals(componentId)
                        && savedLayout.getConnectionLayouts().getFirst().getConnectionId().equals(connectionId)
                        && savedLayout.getInteractionLayouts().getFirst().getInteractionId().equals(interactionId)
                        && savedLayout.getComponentLayouts().getFirst().getPosition().getX() == 120.0));
    }

    @Test
    void resolvesCanvasIdForNewEnvironmentComponentLayout() {
        UUID analysisId = UUID.randomUUID();
        UUID environmentCanvasId = UUID.randomUUID();
        UUID environmentId = UUID.randomUUID();
        UUID processId = UUID.randomUUID();
        UUID connectionId = UUID.randomUUID();
        UUID interactionId = UUID.randomUUID();
        ComponentReadDto process = ComponentReadDto.builder()
                .id(processId)
                .name("Process")
                .code("P.01")
                .type("Controlled_Process")
                .border(SOLID)
                .isVisible(true)
                .build();
        ComponentReadDto environmentComponent = ComponentReadDto.builder()
                .id(environmentId)
                .name("Environment")
                .code("Env")
                .type("Environment")
                .border(SOLID)
                .isVisible(true)
                .build();
        InteractionReadDto interaction = InteractionReadDto.builder()
                .id(interactionId)
                .name("Input")
                .code("I.01")
                .interactionType(PROCESS_INPUT)
                .build();
        ConnectionReadDto connection = ConnectionReadDto.builder()
                .id(connectionId)
                .code("Cn.01")
                .source(environmentComponent)
                .target(process)
                .style(SOLID)
                .interactions(List.of(interaction))
                .build();
        FacadeComponentInsertDto processInsert = FacadeComponentInsertDto.builder()
                .canvasId(UUID.randomUUID())
                .name("Process")
                .code("P.01")
                .isVisible(true)
                .border(SOLID)
                .type(CONTROLLED_PROCESS)
                .build();
        FacadeInteractionInsertDto interactionInsert = new FacadeInteractionInsertDto();
        interactionInsert.setName("Input");
        interactionInsert.setCode("I.01");
        interactionInsert.setInteractionType(PROCESS_INPUT);
        FacadeConnectionInsertDto connectionInsert = FacadeConnectionInsertDto.builder()
                .canvasId(UUID.randomUUID())
                .code("Cn.01")
                .sourceCode("Env")
                .targetCode("P.01")
                .style(SOLID)
                .interactions(List.of(interactionInsert))
                .build();
        ComponentLayoutInsertDto layoutEnvironment = new ComponentLayoutInsertDto();
        layoutEnvironment.setCanvasId(environmentCanvasId);
        layoutEnvironment.setPosition(new Position(20.0, 30.0));
        layoutEnvironment.setDimensions(new Dimensions(280.0, 140.0));
        LayoutDocumentInsertDto layout = new LayoutDocumentInsertDto(
                1, List.of(layoutEnvironment), List.of(), List.of());
        ControlStructureInsertDto payload = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .environmentIncluded(true)
                .environmentCanvasId(environmentCanvasId)
                .components(List.of(processInsert))
                .connections(List.of(connectionInsert))
                .layout(layout)
                .build();

        when(componentService.findByAnalysisId(analysisId))
                .thenReturn(List.of(), List.of(process, environmentComponent));
        when(connectionService.findByAnalysisId(analysisId))
                .thenReturn(List.of(), List.of(connection));
        when(interactionService.findByAnalysisId(analysisId))
                .thenReturn(List.of(), List.of(interaction));
        when(environmentService.findByAnalysisId(analysisId)).thenReturn(null);
        when(environmentService.insert(analysisId)).thenReturn(
                microstamp.step2.dto.environment.EnvironmentReadDto.builder()
                        .id(environmentId)
                        .name("Environment")
                        .code("Env")
                        .isVisible(true)
                        .border(SOLID)
                        .build());
        when(componentService.insertAfterAnalysisValidation(any())).thenReturn(process);
        when(connectionService.insertAfterAnalysisValidation(any())).thenReturn(connection);
        when(interactionService.insert(any())).thenReturn(interaction);

        service.saveControlStructure(payload);

        verify(controlStructureLayoutService).save(eq(analysisId), argThat(savedLayout ->
                savedLayout.getComponentLayouts().getFirst().getComponentId().equals(environmentId)));
    }

    private void assertInvalidLayout(LayoutDocumentInsertDto layout) {
        UUID analysisId = UUID.randomUUID();
        ControlStructureInsertDto payload = ControlStructureInsertDto.builder()
                .analysisId(analysisId)
                .environmentIncluded(false)
                .components(List.of())
                .connections(List.of())
                .layout(layout)
                .build();

        when(componentService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(connectionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(interactionService.findByAnalysisId(analysisId)).thenReturn(List.of());
        when(environmentService.findByAnalysisId(analysisId)).thenReturn(null);

        assertThrows(Step2InvalidLayoutException.class,
                () -> service.saveControlStructure(payload));
        verify(controlStructureLayoutService, never())
                .save(eq(analysisId), any(LayoutDocumentReadDto.class));
    }
}