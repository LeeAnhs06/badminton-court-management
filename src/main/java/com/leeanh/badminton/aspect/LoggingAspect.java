package com.leeanh.badminton.aspect;

import com.leeanh.badminton.dto.request.BookingRequest;
import com.leeanh.badminton.dto.response.BookingResponse;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.AfterThrowing;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.stereotype.Component;

@Slf4j
@Aspect
@Component
public class LoggingAspect {

    @Around("execution(* com.leeanh.badminton.service.impl.*.*(..))")
    public Object logExecutionTime(ProceedingJoinPoint joinPoint) throws Throwable {
        long startTime = System.currentTimeMillis();
        Object result = joinPoint.proceed();
        long executionTime = System.currentTimeMillis() - startTime;

        log.debug("[PERFORMANCE] {}.{} executed in {} ms",
                joinPoint.getSignature().getDeclaringType().getSimpleName(),
                joinPoint.getSignature().getName(),
                executionTime);

        return result;
    }

    @AfterReturning(
            pointcut = "execution(* com.leeanh.badminton.service.impl.BookingServiceImpl.createBooking(..))",
            returning = "result"
    )
    public void logBookingSuccess(JoinPoint joinPoint, Object result) {
        Object[] args = joinPoint.getArgs();
        Long userId = (Long) args[0];
        BookingRequest request = (BookingRequest) args[1];
        String code = result instanceof BookingResponse br ? br.getBookingCode() : "N/A";

        log.info("[AUDIT - BOOKING CREATED] code={} userId={} courtId={} date={} slotId={}",
                code, userId, request.getCourtId(), request.getBookingDate(), request.getTimeSlotId());
    }

    @AfterThrowing(
            pointcut = "execution(* com.leeanh.badminton.service.impl.BookingServiceImpl.createBooking(..))",
            throwing = "ex"
    )
    public void logBookingFailure(JoinPoint joinPoint, Exception ex) {
        Object[] args = joinPoint.getArgs();
        Long userId = (Long) args[0];
        BookingRequest request = (BookingRequest) args[1];

        log.warn("[AUDIT - BOOKING REJECTED] userId={} courtId={} date={} slotId={} reason={}",
                userId, request.getCourtId(), request.getBookingDate(), request.getTimeSlotId(), ex.getMessage());
    }
}
