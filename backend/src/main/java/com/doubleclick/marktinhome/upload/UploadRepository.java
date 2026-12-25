package com.doubleclick.marktinhome.upload;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UploadRepository extends JpaRepository<Upload, Long> {

    Optional<Upload> findByUrlAndOwnerId(String url, long ownerId);
}
