package microstamp.step2.mapper;

import microstamp.step2.dto.layout.LayoutDocumentReadDto;
import microstamp.step2.layout.ControlStructureLayoutDocument;

public class ControlStructureLayoutMapper {


    public static LayoutDocumentReadDto toLayoutDto (ControlStructureLayoutDocument layout) {
        LayoutDocumentReadDto dto = new LayoutDocumentReadDto();

        dto.setSchemaVersion(layout.getSchemaVersion());
        dto.setComponentLayouts(layout.getComponentLayouts());
        dto.setConnectionLayouts(layout.getConnectionLayouts());
        dto.setInteractionLayouts(layout.getInteractionLayouts());

        return dto;
    }

    public static ControlStructureLayoutDocument toDocument (LayoutDocumentReadDto dto) {
        ControlStructureLayoutDocument document = new ControlStructureLayoutDocument();

        document.setSchemaVersion(dto.getSchemaVersion());
        document.setComponentLayouts(dto.getComponentLayouts());
        document.setConnectionLayouts(dto.getConnectionLayouts());
        document.setInteractionLayouts(dto.getInteractionLayouts());

        return document;
    }
}
