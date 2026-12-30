package com.hyun.project_roommate.service;

import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.LongAdder;
import jakarta.servlet.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.*;

@Component
public class PilotMetrics implements WebMvcConfigurer,HandlerInterceptor {
    private final LongAdder total=new LongAdder(), errors=new LongAdder(), throttled=new LongAdder(), slow=new LongAdder();
    private final Set<Long> active=new HashSet<>();
    private LocalDate day;
    private static final String TIMER=PilotMetrics.class.getName();
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/api/**");
    }
    private synchronized int daily(Long id) {
        var date=LocalDate.now(ZoneId.of("Asia/Seoul"));
        if(!date.equals(day)){day=date;active.clear();}
        if(id!=null)active.add(id);
        return active.size();
    }
    @Override public boolean preHandle(HttpServletRequest request,HttpServletResponse response,Object handler) {
        request.setAttribute(TIMER,System.nanoTime());
        return true;
    }
    @Override public void afterCompletion(HttpServletRequest req,HttpServletResponse res,Object handler,Exception failure) {
        total.increment();
        if(failure!=null || res.getStatus()>=500)errors.increment();
        if(res.getStatus()==429)throttled.increment();
        if(req.getAttribute(TIMER) instanceof Long t && System.nanoTime()-t>1_000_000_000L)slow.increment();
        if(res.getStatus()/100==2)daily(com.hyun.project_roommate.jwt.JwtTokenProvider.sessionMember(req.getUserPrincipal()));
    }
    public Map<String,Long> snapshot(){
        return Map.of("requests",total.sum(),"errors",errors.sum(),"slow",slow.sum(),"limited",throttled.sum(),
                "activeToday",(long)daily(null),"uptime",java.lang.management.ManagementFactory.getRuntimeMXBean().getUptime()/1000,
                "heapMB",(Runtime.getRuntime().totalMemory()-Runtime.getRuntime().freeMemory())/1048576);
    }
}
