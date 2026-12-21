package microstamp.step2.dto.layout;

import lombok.*;
import microstamp.step2.layout.ComponentLayout;
import microstamp.step2.layout.ConnectionLayout;
import microstamp.step2.layout.InteractionLayout;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LayoutDocumentReadDto {
    private int schemaVersion;
    private List<ComponentLayout> componentLayouts;
    private List<ConnectionLayout> connectionLayouts;
    private List<InteractionLayout> interactionLayouts;
}
