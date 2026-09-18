package com.ssafy.apseogage.financial.datasource.presentation;

import com.ssafy.apseogage.financial.common.error.BusinessException;
import com.ssafy.apseogage.financial.common.error.ErrorCode;
import com.ssafy.apseogage.financial.common.web.InternalContext;
import com.ssafy.apseogage.financial.datasource.infrastructure.ProviderBusinessBinding;
import org.springframework.stereotype.Component;

/** Bind only a validated internal Gateway context. Never accept an end-user identity override. */
@Component
public class ProviderIdentityContext {
 private final ProviderBusinessBinding bindings;
 public ProviderIdentityContext(ProviderBusinessBinding bindings) { this.bindings = bindings; }
 public void bind(InternalContext context, String publicId, boolean required) {
  if (publicId == null && !required) return;
  if (!"gateway-api".equals(context.caller()) && !"gateway".equals(context.caller()))
   throw new BusinessException(ErrorCode.UNAUTHORIZED);
  bindings.bind(context.businessId(), publicId);
 }
}
