package com.example.usermgmt.gym.repository;

import com.example.usermgmt.gym.entity.Trainer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TrainerRepository extends JpaRepository<Trainer, Integer> {
    List<Trainer> findAllByOrderByLastNameAscFirstNameAsc();
}
