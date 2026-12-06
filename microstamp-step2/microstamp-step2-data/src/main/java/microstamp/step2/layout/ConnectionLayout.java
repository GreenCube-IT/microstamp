package microstamp.step2.layout;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class ConnectionLayout {
    private UUID connectionId;
    private Anchor sourceAnchor;
    private Anchor targetAnchor;
}
