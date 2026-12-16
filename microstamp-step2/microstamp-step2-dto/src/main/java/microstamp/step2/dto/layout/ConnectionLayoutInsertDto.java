package microstamp.step2.dto.layout;

import jakarta.validation.Valid;
import lombok.*;
import microstamp.step2.layout.Anchor;

import java.util.UUID;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConnectionLayoutInsertDto {
    private UUID connectionId;
    private UUID canvasId;

    @Valid
    private Anchor sourceAnchor;

    @Valid
    private Anchor targetAnchor;
}
