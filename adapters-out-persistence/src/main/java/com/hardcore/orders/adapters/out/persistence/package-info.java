/**
 * Outbound persistence adapter (driven).
 *
 * <p>JPA/JDBC implementations of repository ports, plus the outbox and inbox tables.
 * Persistence entities are separate from domain objects; mappers in this package convert
 * both ways. JPA annotations never appear in {@code domain}.
 */
package com.hardcore.orders.adapters.out.persistence;
