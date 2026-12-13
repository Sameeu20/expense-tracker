package com.expensetracker.core.support;

import org.junit.jupiter.api.extension.ConditionEvaluationResult;
import org.junit.jupiter.api.extension.ExecutionCondition;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.testcontainers.DockerClientFactory;

class InfrastructureCondition implements ExecutionCondition {

    @Override
    public ConditionEvaluationResult evaluateExecutionCondition(ExtensionContext context) {
        if (TestInfrastructure.useExternalServers()) {
            return ConditionEvaluationResult.enabled("Using TEST_DB_URL and TEST_REDIS_HOST");
        }
        return DockerClientFactory.instance().isDockerAvailable()
                ? ConditionEvaluationResult.enabled("Docker available for Testcontainers")
                : ConditionEvaluationResult.disabled("Needs Docker or TEST_DB_URL to run");
    }
}
