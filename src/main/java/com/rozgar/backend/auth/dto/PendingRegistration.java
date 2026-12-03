package com.rozgar.backend.auth.dto;
/*
*Held is redis
* Password is BCrypted
*/
public record PendingRegistration(
        String name,
        String email,
        String passwordHash
) {}
