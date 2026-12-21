package microstamp.step2.layout;

import lombok.Getter;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
public class ComponentLayout {
    private UUID componentId;
    private Position position;
    private Dimensions dimensions;
}
