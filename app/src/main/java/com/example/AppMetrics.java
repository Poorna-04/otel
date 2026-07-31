package com.example;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.api.metrics.LongCounter;
import io.opentelemetry.api.metrics.LongHistogram;
import io.opentelemetry.api.metrics.Meter;
import io.opentelemetry.api.metrics.ObservableLongGauge;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;

import java.util.concurrent.atomic.AtomicLong;

/**
 * AppMetrics — all 3 metric types using pure OTel API
 *
 * COUNTER   → only goes UP   (total requests, total errors)
 * GAUGE     → up AND down    (active users right now)
 * HISTOGRAM → many durations (order latency → p50/p95/p99)
 */
@ApplicationScoped
public class AppMetrics {

    private static final Logger LOG = Logger.getLogger(AppMetrics.class);

    private final LongCounter helloCounter;
    private final LongCounter orderCounter;
    private final LongCounter errorCounter;
    private final LongHistogram orderDuration;
    private final AtomicLong activeUsersValue = new AtomicLong(0);

    @SuppressWarnings("unused")
    private final ObservableLongGauge activeUsersGauge;

    @Inject
    public AppMetrics(OpenTelemetry openTelemetry) {
        LOG.infof("=== AppMetrics starting. OTel impl: %s",
            openTelemetry.getClass().getName());

        Meter meter = openTelemetry.getMeter("otel-app");

        helloCounter = meter
            .counterBuilder("app.hello.requests")
            .setDescription("Number of times /hello was called")
            .setUnit("requests")
            .build();

        orderCounter = meter
            .counterBuilder("app.order.requests")
            .setDescription("Number of times /order was called")
            .setUnit("requests")
            .build();

        errorCounter = meter
            .counterBuilder("app.errors")
            .setDescription("Number of errors")
            .setUnit("errors")
            .build();

        orderDuration = meter
            .histogramBuilder("app.order.duration")
            .setDescription("Order processing time in milliseconds")
            .setUnit("ms")
            .ofLongs()
            .build();

        activeUsersGauge = meter
            .gaugeBuilder("app.active.users")
            .setDescription("Currently active users")
            .setUnit("users")
            .ofLongs()
            .buildWithCallback(obs -> obs.record(activeUsersValue.get()));

        LOG.infof("=== AppMetrics ready. Meter impl: %s", meter.getClass().getName());
    }

    public void incrementHello()                  { helloCounter.add(1); }
    public void incrementOrder()                  { orderCounter.add(1); }
    public void recordOrderDuration(long ms)      { orderDuration.record(ms); }
    public void setActiveUsers(long count)        { activeUsersValue.set(count); }
    public long getActiveUsers()                  { return activeUsersValue.get(); }

    public void incrementError(String endpoint) {
        errorCounter.add(1,
            Attributes.of(AttributeKey.stringKey("endpoint"), endpoint));
    }
}
