package com.example.app.repository.jpa;

import com.example.app.domain.Developer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/** Spring Data репозиторій студій. Похідний метод шукає студію за точною назвою. */
public interface DeveloperJpaRepository extends JpaRepository<Developer, Long> {

    Optional<Developer> findByName(String name);
}
