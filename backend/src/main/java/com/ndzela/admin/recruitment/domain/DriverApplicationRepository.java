package com.ndzela.admin.recruitment.domain;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.UUID;

public interface DriverApplicationRepository extends JpaRepository<DriverApplication, UUID> {
    // `from`/`to` are always given (never null): Postgres cannot infer a bind parameter's type from an "is null" check alone.
    @Query("""
            select a from DriverApplication a
            where a.status in :statuses
              and (lower(a.firstName) like :q or lower(a.lastName) like :q or lower(a.phone) like :q or lower(coalesce(a.email, '')) like :q)
              and a.createdAt >= :from and a.createdAt <= :to
            order by a.createdAt desc""")
    Page<DriverApplication> search(@Param("statuses") Collection<ApplicationStatus> statuses, @Param("q") String q,
                                    @Param("from") OffsetDateTime from, @Param("to") OffsetDateTime to, Pageable pageable);

    long countByStatus(ApplicationStatus status);
}
