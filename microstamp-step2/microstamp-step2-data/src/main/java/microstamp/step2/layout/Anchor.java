package microstamp.step2.layout;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import microstamp.step2.enumeration.LayoutAnchorSide;

@Getter
@Setter
@NoArgsConstructor
public class Anchor {
    private LayoutAnchorSide side;
    private Double ratio;

    public Anchor(LayoutAnchorSide side, Double ratio) {
        this.side = side;
        setRatio(ratio);
    }

    public void setRatio(Double ratio) {
        if (ratio == null || !Double.isFinite(ratio) || ratio < 0.0 || ratio > 1.0)
            throw new IllegalArgumentException("ratio must be between [0,1]");

        this.ratio = ratio;
    }
}
