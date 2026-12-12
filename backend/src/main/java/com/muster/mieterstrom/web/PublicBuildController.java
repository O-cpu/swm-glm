package com.muster.mieterstrom.web;

import com.muster.mieterstrom.shared.BerlinClockConfig;
import com.muster.mieterstrom.web.api.PublicApi;
import com.muster.mieterstrom.web.dto.BuildInfoResponse;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Optional;
import org.springframework.boot.info.BuildProperties;
import org.springframework.boot.info.GitProperties;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PublicBuildController implements PublicApi {

    private final Optional<BuildProperties> buildProperties;
    private final Optional<GitProperties> gitProperties;
    private final Clock clock;

    public PublicBuildController(
            Optional<BuildProperties> buildProperties, Optional<GitProperties> gitProperties, Clock clock) {
        this.buildProperties = buildProperties;
        this.gitProperties = gitProperties;
        this.clock = clock;
    }

    @Override
    public ResponseEntity<BuildInfoResponse> getBuildInfo() {
        String version = buildProperties.map(BuildProperties::getVersion).orElse("dev");
        String commit = gitProperties.map(GitProperties::getShortCommitId).orElse("unknown");
        Instant buildTime = buildProperties
                .map(BuildProperties::getTime)
                .or(() -> gitProperties.map(GitProperties::getCommitTime))
                .orElseGet(clock::instant);
        OffsetDateTime timestamp = OffsetDateTime.ofInstant(buildTime, BerlinClockConfig.BERLIN_ZONE);
        return ResponseEntity.ok(new BuildInfoResponse(version, commit, timestamp));
    }
}
