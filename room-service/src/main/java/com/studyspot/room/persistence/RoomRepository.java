package com.studyspot.room.persistence;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface RoomRepository extends JpaRepository<RoomEntity, Long>, JpaSpecificationExecutor<RoomEntity> {

    /** One room with its equipment in a single query (entity graph = left join fetch). */
    @EntityGraph(attributePaths = "equipment")
    Optional<RoomEntity> findWithEquipmentById(Long id);

    /** Second step of the paged search: load equipment for one page of rooms in one query (no N+1). */
    @EntityGraph(attributePaths = "equipment")
    List<RoomEntity> findAllWithEquipmentByIdIn(Collection<Long> ids);

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);
}
