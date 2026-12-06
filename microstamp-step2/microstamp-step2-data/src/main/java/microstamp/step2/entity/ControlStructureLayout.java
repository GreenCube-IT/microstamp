package microstamp.step2.entity;

import jakarta.annotation.Nullable;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import microstamp.step2.layout.ControlStructureLayoutDocument;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.sql.Types;
import java.util.UUID;

@Getter
@Setter
@Entity
@Table(name = "control_structure_layouts")
public class ControlStructureLayout {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @JdbcTypeCode(Types.VARCHAR)
    @Column(name = "id", nullable = false)
    private UUID id;

    @Column(name = "analysis_id", nullable = false, unique = true)
    @JdbcTypeCode(Types.VARCHAR)
    private UUID analysisId;

    @Nullable
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "layout_document")
    private ControlStructureLayoutDocument layoutDocument;
}
