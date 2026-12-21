package microstamp.step2.dto.layout;

import lombok.*;
import microstamp.step2.enumeration.LayoutAnchorSide;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AnchorInsertDto {
    private LayoutAnchorSide side;
    private Double ratio;
}
