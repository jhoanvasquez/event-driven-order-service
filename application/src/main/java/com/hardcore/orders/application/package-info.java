/**
 * Application layer: use cases (driving ports) and driven ports.
 *
 * <p>Depends only on {@code domain}. Must not import anything from {@code adapters} or
 * from Spring. Orchestrates the domain and the outbound ports; holds no business rules
 * that belong on an aggregate. Enforced by ArchUnit.
 */
package com.hardcore.orders.application;
