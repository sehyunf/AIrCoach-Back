package com.app.aircoachback.config;

import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * 컨트롤러 및 서비스 계층의 실행 시간·예외 로깅을 담당하는 횡단 관심사 AOP.
 */
@Slf4j
@Aspect
@Component
public class LoggingAspect {

    private static final long DEFAULT_SLOW_EXECUTION_THRESHOLD_MS = 1000L;
    private static final long DEFAULT_AI_SLOW_EXECUTION_THRESHOLD_MS = 30000L;

    private final long slowExecutionThresholdMs;
    private final long aiSlowExecutionThresholdMs;

    public LoggingAspect(
            @Value("${app.logging.slow-threshold-ms:" + DEFAULT_SLOW_EXECUTION_THRESHOLD_MS + "}") long slowExecutionThresholdMs,
            @Value("${app.logging.ai-slow-threshold-ms:" + DEFAULT_AI_SLOW_EXECUTION_THRESHOLD_MS + "}") long aiSlowExecutionThresholdMs
    ) {
        this.slowExecutionThresholdMs = slowExecutionThresholdMs;
        this.aiSlowExecutionThresholdMs = aiSlowExecutionThresholdMs;
    }

    @Pointcut("within(com.app.aircoachback.controller..*)")
    public void controllerLayer() {
    }

    @Pointcut("within(com.app.aircoachback.service..*)")
    public void serviceLayer() {
    }

    @Around("controllerLayer()")
    public Object logControllerExecution(ProceedingJoinPoint joinPoint) throws Throwable {
        return executeWithTiming(joinPoint, "API", false);
    }

    @Around("serviceLayer()")
    public Object logServiceExecution(ProceedingJoinPoint joinPoint) throws Throwable {
        return executeWithTiming(joinPoint, "SERVICE", true);
    }

    private Object executeWithTiming(
            ProceedingJoinPoint joinPoint,
            String layer,
            boolean debugOnlySuccess
    ) throws Throwable {
        String signature = joinPoint.getSignature().toShortString();
        long startNanos = System.nanoTime();

        try {
            Object result = joinPoint.proceed();
            long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);

            long thresholdMs = isAiCoachingInvocation(joinPoint)
                    ? aiSlowExecutionThresholdMs
                    : slowExecutionThresholdMs;

            if (elapsedMs >= thresholdMs) {
                log.warn("[{}] 지연 실행 감지: {} ({}ms, 기준={}ms)", layer, signature, elapsedMs, thresholdMs);
            } else if (debugOnlySuccess) {
                log.debug("[{}] {} ({}ms)", layer, signature, elapsedMs);
            } else {
                log.info("[{}] {} ({}ms)", layer, signature, elapsedMs);
            }
            return result;
        } catch (Throwable ex) {
            long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startNanos);
            log.error("[{}] 예외 발생: {} ({}ms) - {}", layer, signature, elapsedMs, ex.getMessage());
            throw ex;
        }
    }

    private boolean isAiCoachingInvocation(ProceedingJoinPoint joinPoint) {
        Class<?> declaringType = joinPoint.getSignature().getDeclaringType();
        if (declaringType == null) {
            return false;
        }
        String simpleName = declaringType.getSimpleName();
        return "CoachingController".equals(simpleName) || "CoachingService".equals(simpleName);
    }
}
