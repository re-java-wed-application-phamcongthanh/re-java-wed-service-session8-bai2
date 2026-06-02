package com.example.bai2.aspect;

import com.example.bai2.entity.ErrorLog;
import com.example.bai2.entity.Flight;
import com.example.bai2.entity.Ticket;
import com.example.bai2.repository.ErrorLogRepository;
import com.example.bai2.repository.FlightRepository;
import com.example.bai2.repository.TicketRepository;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.*;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

@Aspect
@Component
@RequiredArgsConstructor
public class TicketAspect {

    private final ErrorLogRepository errorLogRepository;
    private final TicketRepository ticketRepository;
    private final FlightRepository flightRepository;

    @Around(value = "execution(* com.example.bai2.service.TicketService.bookTicket(..))")
    public Object sanitizeData(ProceedingJoinPoint joinPoint) throws Throwable {
        Object[] args = joinPoint.getArgs();
        for (int i = 0; i < args.length; i++) {
            if (args[i] instanceof String && i == 1) { // Assuming passengerName is the second arg
                String passengerName = (String) args[i];
                args[i] = passengerName.trim().toUpperCase();
            }
        }
        return joinPoint.proceed(args);
    }

    @Before(value = "execution(* com.example.bai2.service.TicketService.cancelTicket(..)) && args(ticketId)", argNames = "ticketId")
    public void checkBusinessRule(Long ticketId) {
        Ticket ticket = ticketRepository.findById(ticketId)
                .orElseThrow(() -> new RuntimeException("Ticket not found"));
        Flight flight = flightRepository.findById(ticket.getFlightId())
                .orElseThrow(() -> new RuntimeException("Flight not found"));

        long hoursUntilDeparture = ChronoUnit.HOURS.between(LocalDateTime.now(), flight.getDepartureTime());
        if (hoursUntilDeparture < 24) {
            throw new RuntimeException("Cannot cancel ticket less than 24 hours before departure");
        }
    }

    @AfterThrowing(pointcut = "execution(* com.example.bai2.service.TicketService.*(..))", throwing = "ex")
    public void logFailure(org.aspectj.lang.JoinPoint joinPoint, Exception ex) {
        String methodName = joinPoint.getSignature().getName();
        String exceptionMessage = ex.getMessage();

        ErrorLog errorLog = ErrorLog.builder()
                .timestamp(LocalDateTime.now())
                .methodName(methodName)
                .exceptionMessage(exceptionMessage != null ? exceptionMessage : ex.getClass().getName())
                .build();
        
        errorLogRepository.save(errorLog);
    }
}
