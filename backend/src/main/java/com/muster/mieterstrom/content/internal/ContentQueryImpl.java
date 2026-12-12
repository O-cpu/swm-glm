package com.muster.mieterstrom.content.internal;

import com.muster.mieterstrom.content.api.ContentQuery;
import com.muster.mieterstrom.content.api.SupportContent;
import com.muster.mieterstrom.content.domain.SupportCatalog;
import org.springframework.stereotype.Service;

@Service
public class ContentQueryImpl implements ContentQuery {

    @Override
    public SupportContent getSupportContent() {
        return SupportCatalog.supportContent();
    }
}
