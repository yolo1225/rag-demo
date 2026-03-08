package com.example.filter;

import com.example.utils.JwtUtils;
import jakarta.servlet.*;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.apache.http.HttpStatus;
import org.springframework.util.StringUtils;

import java.io.IOException;

@Slf4j
@WebFilter(urlPatterns = "/*")
public class TokenFilter implements Filter {
    @Override
    public void doFilter(ServletRequest servletRequest, ServletResponse servletResponse, FilterChain filterChain) throws IOException, ServletException {
        HttpServletRequest req=(HttpServletRequest) servletRequest;
        HttpServletResponse res=(HttpServletResponse) servletResponse;
        //1.获取请求url
        String url = req.getRequestURI();
        //判断是否包含login，如果是则是登录操作，放行
        if ("OPTIONS".equalsIgnoreCase(req.getMethod())) {
            filterChain.doFilter(req, res);
            return;
        }
        if (url.contains("/api/login") || url.contains("/api/register")) {
            filterChain.doFilter(req, res);
            return;
        }
        String authorization = req.getHeader("Authorization");
        if (!StringUtils.hasLength(authorization)) {
            res.setStatus(HttpStatus.SC_UNAUTHORIZED);
            return;
        }
        //获取令牌
        String jwt = authorization.replace("Bearer ", "").trim();

        //判断令牌是否存在，如果不存在，返回错误结果（未登录）。
        if(!StringUtils.hasLength(jwt)){
            log.info("获取到jwt令牌为空, 返回错误结果");
            res.setStatus(HttpStatus.SC_UNAUTHORIZED);
            return;
        }
        //解析token，如果解析失败，返回错误结果（未登录）。
        try {
            JwtUtils.parseJWT(jwt);
        } catch (Exception e) {
            res.setStatus(HttpStatus.SC_UNAUTHORIZED);
            return;
        }
        filterChain.doFilter(req, res);
    }
}
