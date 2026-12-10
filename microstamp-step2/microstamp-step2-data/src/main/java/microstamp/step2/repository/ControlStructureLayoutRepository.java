package microstamp.step2.repository;

import microstamp.step2.entity.ControlStructureLayout;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ControlStructureLayoutRepository extends JpaRepository <ControlStructureLayout, UUID>{
   ControlStructureLayout findByAnalysisId(UUID analysisId);
}
