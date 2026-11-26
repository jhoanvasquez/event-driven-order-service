/**
 * Inbound REST adapter (driving).
 *
 * <p>Controllers call use-case ports only — never repositories. Request/response bodies
 * are records local to this adapter; domain objects do not leak out as DTOs. Errors are
 * returned as RFC 9457 Problem Details.
 */
package com.hardcore.orders.adapters.in.rest;
