@echo off
:: 1. 启动后端（新窗口）
start "Backend - SpringBoot" cmd /k "cd demo && mvn spring-boot:run"

:: 2. 启动前端（新窗口），启动完成后打开浏览器
start "Frontend - Vue3" cmd /k "cd vue3-demo && npm run dev"

start http://localhost:5173/

