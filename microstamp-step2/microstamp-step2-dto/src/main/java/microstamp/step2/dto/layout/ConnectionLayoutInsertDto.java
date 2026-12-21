package microstamp.step2.dto.layout;

import jakarta.validation.Valid;
import lombok.*;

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
    private AnchorInsertDto sourceAnchor;

    @Valid
    private AnchorInsertDto targetAnchor;
}
