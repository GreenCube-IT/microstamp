package microstamp.step2.dto.layout;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.util.List;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LayoutDocumentInsertDto {
    private int schemaVersion;

    @NotNull
    @Valid
    private List<ComponentLayoutInsertDto> componentLayouts;

    @NotNull
    @Valid
    private List<ConnectionLayoutInsertDto> connectionLayouts;

    @NotNull
    @Valid
    private List<InteractionLayoutInsertDto> interactionLayouts;
}
