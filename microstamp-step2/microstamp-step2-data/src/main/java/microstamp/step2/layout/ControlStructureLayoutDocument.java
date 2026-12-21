package microstamp.step2.layout;

import lombok.*;

import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class ControlStructureLayoutDocument {

    private int schemaVersion;
    private List<ComponentLayout> componentLayouts;
    private List<ConnectionLayout> connectionLayouts;
    private List<InteractionLayout> interactionLayouts;
}
