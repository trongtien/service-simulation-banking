package com.site.corebanking.core.services;

import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.function.Supplier;

import jakarta.servlet.http.HttpServletRequest;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.authorization.AuthorityAuthorizationManager;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerExecutionChain;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.web.util.ServletRequestPathUtils;

import com.site.corebanking.core.annotation.PrivateEndpoint;
import com.site.corebanking.core.annotation.PublicEndpoint;
import com.site.corebanking.core.annotation.RequireRole;
import com.site.corebanking.core.enums.RoleEnum;

@Component
public class SecurityEndpointAccessManagerService implements AuthorizationManager<RequestAuthorizationContext> {

    private record Access(boolean isPublic, RoleEnum... roles) {
    }

    private static final Access ADMIN_ONLY = new Access(false, RoleEnum.ADMIN);

    private final RequestMappingHandlerMapping handlerMapping;

    public SecurityEndpointAccessManagerService(
            @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping handlerMapping) {
        this.handlerMapping = handlerMapping;
    }

    public boolean isPublic(HttpServletRequest request) {
        return accessOf(request).isPublic();
    }

    public static boolean canAccess(Method method, RoleEnum role) {
        Access access = accessOf(method, method.getDeclaringClass());
        return access.isPublic() || Arrays.asList(access.roles()).contains(role);
    }

    @Override
    public AuthorizationResult authorize(Supplier<? extends Authentication> authentication,
            RequestAuthorizationContext context) {
        String[] roles = Arrays.stream(accessOf(context.getRequest()).roles())
                .map(RoleEnum::name)
                .toArray(String[]::new);
        return AuthorityAuthorizationManager.<RequestAuthorizationContext>hasAnyRole(roles)
                .authorize(authentication, context);
    }

    private Access accessOf(HttpServletRequest request) {
        HandlerMethod handler = findHandler(request);
        if (handler == null) {
            return ADMIN_ONLY;
        }
        return accessOf(handler.getMethod(), handler.getBeanType());
    }

    private static Access accessOf(Method method, Class<?> controller) {
        Access access = read(method);
        if (access == null) {
            access = read(controller);
        }
        return access != null ? access : ADMIN_ONLY;
    }

    private static Access read(AnnotatedElement element) {
        RequireRole requireRole = AnnotatedElementUtils.findMergedAnnotation(element, RequireRole.class);
        if (requireRole != null) {
            return new Access(false, requireRole.value());
        }
        if (AnnotatedElementUtils.hasAnnotation(element, PrivateEndpoint.class)) {
            return new Access(false, RoleEnum.values());
        }
        if (AnnotatedElementUtils.hasAnnotation(element, PublicEndpoint.class)) {
            return new Access(true);
        }
        return null;
    }

    private HandlerMethod findHandler(HttpServletRequest request) {
        try {
            ServletRequestPathUtils.parseAndCache(request);
            HandlerExecutionChain chain = handlerMapping.getHandler(request);
            return chain != null && chain.getHandler() instanceof HandlerMethod method ? method : null;
        } catch (Exception ex) {
            return null;
        }
    }
}
