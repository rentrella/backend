package com.example.rentrella.auth.repository;

import com.example.rentrella.auth.domain.WithdrawnAdmin;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WithdrawnAdminRepository extends JpaRepository<WithdrawnAdmin, String> {
}
