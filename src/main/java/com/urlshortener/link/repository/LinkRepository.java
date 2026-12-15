package com.urlshortener.link.repository;

import com.urlshortener.link.model.Link;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LinkRepository extends JpaRepository<Link, Long> {
}
