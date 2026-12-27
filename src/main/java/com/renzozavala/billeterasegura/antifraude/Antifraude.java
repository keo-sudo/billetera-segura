package com.renzozavala.billeterasegura.antifraude;

import com.renzozavala.billeterasegura.antifraude.EvaluadorRiesgo.Envio;
import com.renzozavala.billeterasegura.antifraude.EvaluadorRiesgo.Resultado;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class Antifraude {

    // Spring reune aqui a todos los evaluadores. La IA se sumara sola cuando exista.
    private final List<EvaluadorRiesgo> evaluadores;
    private final EntityManager base;
    private final int umbral;
    private final int umbralConGuardian;

    public Antifraude(
            List<EvaluadorRiesgo> evaluadores,
            EntityManager base,
            @Value("${app.antifraude.umbral}") int umbral,
            @Value("${app.antifraude.umbral-con-guardian}") int umbralConGuardian) {
        this.evaluadores = evaluadores;
        this.base = base;
        this.umbral = umbral;
        this.umbralConGuardian = umbralConGuardian;
    }

    public List<Resultado> evaluar(Envio envio) {
        return evaluadores.stream().map(evaluador -> evaluador.evaluar(envio)).toList();
    }

    /**
     * Solo las reglas pueden retener. Los demas puntajes son informativos.
     * Con guardian se retiene antes, porque hay alguien que puede aprobar el envio.
     */
    public boolean debeRetener(List<Resultado> resultados, boolean conGuardian) {
        int minimo = conGuardian ? umbralConGuardian : umbral;
        return resultados.stream()
                .filter(resultado -> ReglasAntifraude.ORIGEN.equals(resultado.origen()))
                .anyMatch(resultado -> resultado.puntaje() >= minimo);
    }

    @Transactional
    public void guardar(UUID transferenciaId, List<Resultado> resultados) {
        resultados.forEach(resultado -> base.persist(new EvaluacionRiesgo(transferenciaId, resultado)));
    }
}
