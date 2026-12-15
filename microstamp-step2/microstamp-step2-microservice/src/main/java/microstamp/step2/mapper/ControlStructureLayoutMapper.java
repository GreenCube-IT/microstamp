package microstamp.step2.mapper;

import microstamp.step2.dto.layout.LayoutDto;
import microstamp.step2.layout.ControlStructureLayoutDocument;

public class ControlStructureLayoutMapper {


    public static LayoutDto toLayoutDto (ControlStructureLayoutDocument layout) {
        LayoutDto dto = new LayoutDto();

        dto.setSchemaVersion(layout.getSchemaVersion());
        dto.setComponentLayouts(layout.getComponentLayouts());
        dto.setConnectionLayouts(layout.getConnectionLayouts());
        dto.setInteractionLayouts(layout.getInteractionLayouts());

        return dto;
    }
}
