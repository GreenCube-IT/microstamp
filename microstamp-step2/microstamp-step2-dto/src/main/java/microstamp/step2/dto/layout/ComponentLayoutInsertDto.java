package microstamp.step2.dto.layout;

import jakarta.validation.Valid;
import lombok.*;
import microstamp.step2.layout.Dimensions;
import microstamp.step2.layout.Position;

import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ComponentLayoutInsertDto {
    private UUID componentId;
    private UUID canvasId;

    @Valid
    private Position position;

    @Valid
    private Dimensions dimensions;
}
