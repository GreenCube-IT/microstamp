package microstamp.step2.dto.layout;

import jakarta.validation.Valid;
import lombok.*;
import microstamp.step2.layout.Position;

import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InteractionLayoutInsertDto {
    private UUID interactionId;
    private UUID canvasId;
    private Double distance;

    @Valid
    private Position layoutOffset;
}
