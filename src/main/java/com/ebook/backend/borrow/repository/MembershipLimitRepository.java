package com.ebook.backend.borrow.repository;

import com.ebook.backend.borrow.entity.MembershipLimit;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;

public interface MembershipLimitRepository extends ReactiveCrudRepository<MembershipLimit, String> {
}
