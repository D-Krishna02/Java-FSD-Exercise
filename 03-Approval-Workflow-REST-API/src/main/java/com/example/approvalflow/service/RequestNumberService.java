package com.example.approvalflow.service;

import com.example.approvalflow.repository.RequestRepository;
import org.springframework.stereotype.Service;

import java.time.Year;
import java.time.ZoneOffset;

/**
 * Generates request numbers in the format REQ-YYYY-NNNNNN (e.g. REQ-2026-000014).
 *
 * The next number is "highest existing number for this year + 1". This alone is not
 * safe under concurrency, so it is paired with the unique index on requests.requestNo:
 * if two requests pick the same number, MongoDB rejects the second insert with a
 * duplicate-key error and RequestService retries with a fresh number. No third
 * (counter) collection is needed, and count()+1 is not used.
 */
@Service
public class RequestNumberService {

    private final RequestRepository requestRepository;

    public RequestNumberService(RequestRepository requestRepository) {
        this.requestRepository = requestRepository;
    }

    public String next() {
        String prefix = "REQ-" + Year.now(ZoneOffset.UTC).getValue() + "-";
        long last = requestRepository.findTopByRequestNoStartingWithOrderByRequestNoDesc(prefix)
                .map(r -> Long.parseLong(r.getRequestNo().substring(prefix.length())))
                .orElse(0L);
        return prefix + String.format("%06d", last + 1);
    }
}
