package com.ndzela.admin.recruitment.domain;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ContactReplyRepository extends JpaRepository<ContactReply, UUID> {
    List<ContactReply> findByMessageIdInOrderBySentAt(Collection<UUID> messageIds);

    Optional<ContactReply> findByIdAndMessageId(UUID id, UUID messageId);
}
