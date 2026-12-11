package com.ndzela.admin.audit.api.dto;

import com.ndzela.admin.audit.domain.AuditedPage;
import jakarta.validation.constraints.NotNull;

public record PageViewRequest(@NotNull AuditedPage page) {}
