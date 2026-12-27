package com.renzozavala.billeterasegura.proteccion;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.function.Function;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class LimitesConfig implements WebMvcConfigurer {

    private final LimiteDeIntentos limites;

    public LimitesConfig(LimiteDeIntentos limites) {
        this.limites = limites;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registro) {
        registro.addInterceptor(limite("login-ip", HttpServletRequest::getRemoteAddr, 10, Duration.ofMinutes(1)))
                .addPathPatterns("/api/auth/login");
        registro.addInterceptor(limite("registro-ip", HttpServletRequest::getRemoteAddr, 20, Duration.ofHours(1)))
                .addPathPatterns("/api/auth/registro");
        registro.addInterceptor(limite("celular", HttpServletRequest::getRemoteUser, 30, Duration.ofMinutes(10)))
                .addPathPatterns("/api/cuentas/por-celular/**");
        registro.addInterceptor(limite("verificar", HttpServletRequest::getRemoteUser, 30, Duration.ofMinutes(1)))
                .addPathPatterns("/api/comprobantes/verificar");
    }

    /** Se ejecuta antes de la ruta. "quien" indica a quien se le cuenta: una IP o un usuario. */
    private HandlerInterceptor limite(
            String nombre, Function<HttpServletRequest, String> quien, int maximo, Duration duracion) {
        return new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest pedido, HttpServletResponse respuesta, Object destino) {
                limites.registrar(nombre + ":" + quien.apply(pedido), maximo, duracion);
                return true;
            }
        };
    }
}