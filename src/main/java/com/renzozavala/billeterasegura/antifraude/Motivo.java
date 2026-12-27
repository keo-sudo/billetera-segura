package com.renzozavala.billeterasegura.antifraude;

import jakarta.persistence.Embeddable;

@Embeddable
public record Motivo(String codigo, int puntos, String detalle) {
}
