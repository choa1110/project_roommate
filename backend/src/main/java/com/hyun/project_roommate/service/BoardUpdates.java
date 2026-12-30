package com.hyun.project_roommate.service;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

// Send only a refresh hint. All data is fetched through the viewer's normal visibility checks.
@Component
public class BoardUpdates implements WebMvcConfigurer, HandlerInterceptor {
    private final ObjectProvider<SimpMessagingTemplate> broker;
    public BoardUpdates(ObjectProvider<SimpMessagingTemplate> broker) { this.broker=broker; }

    @Override public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(this).addPathPatterns("/api/boards/**","/api/free-posts/**",
                "/api/houses/**","/api/roommates/**","/api/safety/**","/api/members/me");
    }
    @Override public void afterCompletion(HttpServletRequest request,HttpServletResponse response,Object handler,Exception failure) {
        if (failure!=null || response.getStatus()/100!=2 || !java.util.Set.of("POST","PUT","DELETE","PATCH").contains(request.getMethod())) return;
        // Service transactions have returned successfully. No identifiers or content go on this topic.
        String path=request.getRequestURI();
        if(path.endsWith("/video-refresh"))return;
        String scope="refresh";
        for(String b:java.util.List.of("free-posts","roommates","houses"))
            if(path.equals("/api/"+b)||path.startsWith("/api/"+b+"/")||path.startsWith("/api/boards/"+b+"/"))scope=b;
        broker.getObject().convertAndSend("/sub/boards",scope);
    }
}
