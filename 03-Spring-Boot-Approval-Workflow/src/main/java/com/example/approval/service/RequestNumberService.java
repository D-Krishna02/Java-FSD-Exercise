package com.example.approval.service;

import java.time.Year;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Generates REQ-2026-1A2B3C4D style numbers. Uniqueness is backed by the unique index on requestNo. */
@Service
public class RequestNumberService {

    public String next() {
        String suffix = UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        return "REQ-" + Year.now(ZoneOffset.UTC).getValue() + "-" + suffix;
    }
}
