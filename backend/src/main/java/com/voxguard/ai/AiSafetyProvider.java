package com.voxguard.ai;

public interface AiSafetyProvider {
    String getProviderName();
    AiDtos.AiAnalysisResult analyze(AiDtos.AiAnalysisRequest request);
}
