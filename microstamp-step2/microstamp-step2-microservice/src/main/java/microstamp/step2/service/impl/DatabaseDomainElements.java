package microstamp.step2.service.impl;

import lombok.*;
import microstamp.step2.dto.component.ComponentReadDto;
import microstamp.step2.dto.connection.ConnectionReadDto;
import microstamp.step2.dto.interaction.InteractionReadDto;

import java.util.List;

@Getter
@Builder
@AllArgsConstructor
public class DatabaseDomainElements {

    private List<ComponentReadDto> dbComponents;
    private List<ConnectionReadDto> dbConnections;
    private List<InteractionReadDto> dbInteractions;
}
