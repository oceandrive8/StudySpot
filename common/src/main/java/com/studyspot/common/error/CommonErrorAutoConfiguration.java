package com.studyspot.common.error;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Import;

/**
 * Any servlet service that depends on {@code common} gets {@link GlobalExceptionHandler}
 * without extra configuration. The reactive gateway is skipped.
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@ConditionalOnClass(name = "org.springframework.web.servlet.DispatcherServlet")
@Import(GlobalExceptionHandler.class)
public class CommonErrorAutoConfiguration {
}
