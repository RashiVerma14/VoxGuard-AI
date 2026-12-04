package com.voxguard.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "voxguard")
public class VoxGuardProperties {

    private Security security = new Security();
    private Ingestion ingestion = new Ingestion();
    private Ai ai = new Ai();
    private Risk risk = new Risk();
    private Anomaly anomaly = new Anomaly();
    private Demo demo = new Demo();

    public Security getSecurity() { return security; }
    public void setSecurity(Security security) { this.security = security; }

    public Ingestion getIngestion() { return ingestion; }
    public void setIngestion(Ingestion ingestion) { this.ingestion = ingestion; }

    public Ai getAi() { return ai; }
    public void setAi(Ai ai) { this.ai = ai; }

    public Risk getRisk() { return risk; }
    public void setRisk(Risk risk) { this.risk = risk; }

    public Anomaly getAnomaly() { return anomaly; }
    public void setAnomaly(Anomaly anomaly) { this.anomaly = anomaly; }

    public Demo getDemo() { return demo; }
    public void setDemo(Demo demo) { this.demo = demo; }

    public static class Security {
        private String jwtSecret;
        private long jwtExpirationMs = 86400000L;
        private List<String> corsAllowedOrigins = List.of("http://localhost:5173", "http://localhost:3000");

        public String getJwtSecret() { return jwtSecret; }
        public void setJwtSecret(String jwtSecret) { this.jwtSecret = jwtSecret; }
        public long getJwtExpirationMs() { return jwtExpirationMs; }
        public void setJwtExpirationMs(long jwtExpirationMs) { this.jwtExpirationMs = jwtExpirationMs; }
        public List<String> getCorsAllowedOrigins() { return corsAllowedOrigins; }
        public void setCorsAllowedOrigins(List<String> corsAllowedOrigins) { this.corsAllowedOrigins = corsAllowedOrigins; }
    }

    public static class Ingestion {
        private int rateLimitPerMinute = 1200;
        private int maxBatchSize = 250;
        private int maxTranscriptLength = 65000;
        private String messagingMode = "in-memory";
        private String kafkaTopic = "voxguard.conversations.ingest";
        private String kafkaDltTopic = "voxguard.conversations.dlt";
        private int consumerConcurrency = 4;

        public int getRateLimitPerMinute() { return rateLimitPerMinute; }
        public void setRateLimitPerMinute(int rateLimitPerMinute) { this.rateLimitPerMinute = rateLimitPerMinute; }
        public int getMaxBatchSize() { return maxBatchSize; }
        public void setMaxBatchSize(int maxBatchSize) { this.maxBatchSize = maxBatchSize; }
        public int getMaxTranscriptLength() { return maxTranscriptLength; }
        public void setMaxTranscriptLength(int maxTranscriptLength) { this.maxTranscriptLength = maxTranscriptLength; }
        public String getMessagingMode() { return messagingMode; }
        public void setMessagingMode(String messagingMode) { this.messagingMode = messagingMode; }
        public String getKafkaTopic() { return kafkaTopic; }
        public void setKafkaTopic(String kafkaTopic) { this.kafkaTopic = kafkaTopic; }
        public String getKafkaDltTopic() { return kafkaDltTopic; }
        public void setKafkaDltTopic(String kafkaDltTopic) { this.kafkaDltTopic = kafkaDltTopic; }
        public int getConsumerConcurrency() { return consumerConcurrency; }
        public void setConsumerConcurrency(int consumerConcurrency) { this.consumerConcurrency = consumerConcurrency; }
    }

    public static class Ai {
        private String provider = "mock";
        private String baseUrl = "https://api.groq.com/openai/v1";
        private String apiKey = "";
        private String model = "llama-3.3-70b-versatile";
        private int timeoutMs = 8000;
        private int maxRetries = 2;
        private double lowConfidenceThreshold = 0.55;

        public String getProvider() { return provider; }
        public void setProvider(String provider) { this.provider = provider; }
        public String getBaseUrl() { return baseUrl; }
        public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
        public String getApiKey() { return apiKey; }
        public void setApiKey(String apiKey) { this.apiKey = apiKey; }
        public String getModel() { return model; }
        public void setModel(String model) { this.model = model; }
        public int getTimeoutMs() { return timeoutMs; }
        public void setTimeoutMs(int timeoutMs) { this.timeoutMs = timeoutMs; }
        public int getMaxRetries() { return maxRetries; }
        public void setMaxRetries(int maxRetries) { this.maxRetries = maxRetries; }
        public double getLowConfidenceThreshold() { return lowConfidenceThreshold; }
        public void setLowConfidenceThreshold(double lowConfidenceThreshold) { this.lowConfidenceThreshold = lowConfidenceThreshold; }
    }

    public static class Risk {
        private Weights weights = new Weights();
        private double aggregationAlpha = 0.72;

        public Weights getWeights() { return weights; }
        public void setWeights(Weights weights) { this.weights = weights; }
        public double getAggregationAlpha() { return aggregationAlpha; }
        public void setAggregationAlpha(double aggregationAlpha) { this.aggregationAlpha = aggregationAlpha; }

        public static class Weights {
            private double critical = 100.0;
            private double high = 75.0;
            private double medium = 45.0;
            private double low = 20.0;

            public double getCritical() { return critical; }
            public void setCritical(double critical) { this.critical = critical; }
            public double getHigh() { return high; }
            public void setHigh(double high) { this.high = high; }
            public double getMedium() { return medium; }
            public void setMedium(double medium) { this.medium = medium; }
            public double getLow() { return low; }
            public void setLow(double low) { this.low = low; }
        }
    }

    public static class Anomaly {
        private int minBaselineSamples = 10;
        private double zScoreThreshold = 2.0;
        private int recentWindowMinutes = 60;

        public int getMinBaselineSamples() { return minBaselineSamples; }
        public void setMinBaselineSamples(int minBaselineSamples) { this.minBaselineSamples = minBaselineSamples; }
        public double getZScoreThreshold() { return zScoreThreshold; }
        public void setZScoreThreshold(double zScoreThreshold) { this.zScoreThreshold = zScoreThreshold; }
        public int getRecentWindowMinutes() { return recentWindowMinutes; }
        public void setRecentWindowMinutes(int recentWindowMinutes) { this.recentWindowMinutes = recentWindowMinutes; }
    }

    public static class Demo {
        private boolean seedEnabled = true;

        public boolean isSeedEnabled() { return seedEnabled; }
        public void setSeedEnabled(boolean seedEnabled) { this.seedEnabled = seedEnabled; }
    }
}
