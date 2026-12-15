package com.urlshortener.link.repository;

import com.urlshortener.link.model.Link;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LinkRepository extends JpaRepository<Link, Long> {

    // One page of a user's own links
    Page<Link> findByOwnerId(Long ownerId, Pageable pageable);

    // Finds the link only when it belongs to this user
    Optional<Link> findByIdAndOwnerId(Long id, Long ownerId);
}
