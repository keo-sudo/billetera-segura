package com.renzozavala.billeterasegura.usuario;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Entity
@Table(name = "usuarios")
public class Usuario {

    public enum Rol {
        CLIENTE,
        ANALISTA
    }

    @Id
    private UUID id;

    @Column(nullable = false, length = 100)
    private String nombre;

    @Column(nullable = false, length = 254)
    private String correo;

    @Column(length = 9)
    private String celular;

    @Column(name = "contrasena_hash", nullable = false, length = 100)
    private String contrasenaHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Rol rol;

    @Column(name = "creado_en", nullable = false)
    private Instant creadoEn;

    protected Usuario() {
        // Lo necesita JPA
    }

    public Usuario(String nombre, String correo, String celular, String contrasenaHash) {
        this.id = UUID.randomUUID();
        this.nombre = nombre;
        this.correo = correo;
        this.celular = celular;
        this.contrasenaHash = contrasenaHash;
        this.rol = Rol.CLIENTE;
        this.creadoEn = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public UUID getId() {
        return id;
    }

    public String getNombre() {
        return nombre;
    }

    public String getCorreo() {
        return correo;
    }

    public String getCelular() {
        return celular;
    }

    public String getContrasenaHash() {
        return contrasenaHash;
    }

    public Rol getRol() {
        return rol;
    }
}