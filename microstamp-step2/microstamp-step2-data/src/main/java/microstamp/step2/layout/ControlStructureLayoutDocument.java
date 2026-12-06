package microstamp.step2.layout;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class ControlStructureLayoutDocument {

    private int schemaVersion;
    private List<ComponentLayout> componentLayouts;
    private List<ConnectionLayout> connectionLayouts;
    private List<InteractionLayout> interactionLayouts;
}
