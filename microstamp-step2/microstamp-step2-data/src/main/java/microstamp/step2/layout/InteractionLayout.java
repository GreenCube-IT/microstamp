package microstamp.step2.layout;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
@NoArgsConstructor
public class InteractionLayout {
    private UUID interactionId;
    private Double distance;
    private Position layoutOffset;

    public InteractionLayout(UUID interactionId, Double distance, Position layoutOffset) {
        this.interactionId = interactionId;
        setDistance(distance);
        this.layoutOffset = layoutOffset;
    }

    public void setDistance(Double distance) {
        if (distance == null || !Double.isFinite(distance) || distance < 0.0 || distance > 1.0)
            throw new IllegalArgumentException("distance must be between [0,1]");

        this.distance = distance;
    }
}
