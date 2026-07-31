package com.example;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Scope;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.logging.Logger;

import java.util.Random;

@Path("/")
public class GreetingResource {

    private static final Logger LOG = Logger.getLogger(GreetingResource.class);
    private static final Random RANDOM = new Random();

    @Inject
    AppMetrics metrics;

    @Inject
    Tracer tracer;

    // ── GET /hello ───────────────────────────────────────────────
    @GET
    @Path("/hello")
    @Produces(MediaType.APPLICATION_JSON)
    public Response hello() throws InterruptedException {
        LOG.info("GET /hello called");
        metrics.incrementHello();

        int delay = RANDOM.nextInt(300);
        Thread.sleep(delay);

        String json = "{\"message\":\"Hello from pure OpenTelemetry!\",\"delayMs\":" + delay + "}";
        LOG.infof("GET /hello done in %dms", delay);
        return Response.ok(json).build();
    }

    // ── POST /order ──────────────────────────────────────────────
    @POST
    @Path("/order")
    @Produces(MediaType.APPLICATION_JSON)
    public Response order() {
        LOG.info("POST /order called");
        metrics.incrementOrder();

        long startTime = System.currentTimeMillis();
        Span orderSpan = tracer.spanBuilder("process-order").startSpan();

        try (Scope scope = orderSpan.makeCurrent()) {

            long dbTime = simulateDatabaseSave();
            long paymentTime = simulatePaymentCall();
            long totalTime = System.currentTimeMillis() - startTime;

            orderSpan.setAttribute("order.db_time_ms", dbTime);
            orderSpan.setAttribute("order.payment_time_ms", paymentTime);
            orderSpan.setAttribute("order.total_time_ms", totalTime);
            orderSpan.setStatus(StatusCode.OK);

            metrics.recordOrderDuration(totalTime);

            String json = "{\"status\":\"ORDER_CREATED\","
                + "\"orderId\":\"ORD-" + System.currentTimeMillis() + "\","
                + "\"totalMs\":" + totalTime + ","
                + "\"dbMs\":" + dbTime + ","
                + "\"paymentMs\":" + paymentTime + "}";

            LOG.infof("POST /order done — total=%dms db=%dms payment=%dms", totalTime, dbTime, paymentTime);
            return Response.ok(json).build();

        } catch (Exception e) {
            orderSpan.setStatus(StatusCode.ERROR, e.getMessage());
            orderSpan.recordException(e);
            metrics.incrementError("/order");
            LOG.error("Order failed", e);
            return Response.serverError()
                .entity("{\"error\":\"" + e.getMessage() + "\"}")
                .build();
        } finally {
            orderSpan.end();
        }
    }

    // ── GET /fail ────────────────────────────────────────────────
    @GET
    @Path("/fail")
    @Produces(MediaType.APPLICATION_JSON)
    public Response fail() {
        LOG.warn("GET /fail called — intentional error");
        metrics.incrementError("/fail");
        throw new RuntimeException("Intentional demo error from /fail");
    }

    // ── GET /users/join ──────────────────────────────────────────
    @GET
    @Path("/users/join")
    @Produces(MediaType.APPLICATION_JSON)
    public Response userJoin() {
        long count = metrics.getActiveUsers() + 1;
        metrics.setActiveUsers(count);
        LOG.infof("User joined. Active: %d", count);
        return Response.ok("{\"event\":\"JOINED\",\"activeUsers\":" + count + "}").build();
    }

    // ── GET /users/leave ─────────────────────────────────────────
    @GET
    @Path("/users/leave")
    @Produces(MediaType.APPLICATION_JSON)
    public Response userLeave() {
        long count = Math.max(0, metrics.getActiveUsers() - 1);
        metrics.setActiveUsers(count);
        LOG.infof("User left. Active: %d", count);
        return Response.ok("{\"event\":\"LEFT\",\"activeUsers\":" + count + "}").build();
    }

    // ── PRIVATE: simulate DB call (child span) ───────────────────
    private long simulateDatabaseSave() {
        Span span = tracer.spanBuilder("db-save-order").startSpan();
        try (Scope s = span.makeCurrent()) {
            long delay = 80 + RANDOM.nextInt(150);
            Thread.sleep(delay);
            span.setAttribute("db.system", "postgresql");
            span.setAttribute("db.operation", "INSERT");
            span.setAttribute("db.table", "orders");
            return delay;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            span.setStatus(StatusCode.ERROR, "interrupted");
            return 0;
        } finally {
            span.end();
        }
    }

    // ── PRIVATE: simulate payment call (child span) ──────────────
    private long simulatePaymentCall() {
        Span span = tracer.spanBuilder("payment-api-call").startSpan();
        try (Scope s = span.makeCurrent()) {
            long delay = 100 + RANDOM.nextInt(250);
            Thread.sleep(delay);
            span.setAttribute("payment.gateway", "stripe");
            span.setAttribute("payment.currency", "USD");
            return delay;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            span.setStatus(StatusCode.ERROR, "interrupted");
            return 0;
        } finally {
            span.end();
        }
    }
}
