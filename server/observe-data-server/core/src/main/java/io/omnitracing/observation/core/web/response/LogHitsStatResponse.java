package io.omnitracing.observation.core.web.response;

import io.omnitracing.observation.core.storage.log.model.HitStat;
import lombok.Data;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Data
public class LogHitsStatResponse {

	private List<Entry> hits;

    public LogHitsStatResponse(List<Entry> hits) {
		this.hits = hits;
	}

	@Getter
	@Setter
	public static final class Entry {

		private Map<String, Object> fields;

		private List<Long> timestamps = new ArrayList<>(0);

		private List<Long> values = new ArrayList<>(0);

		private long total = 0;

	}

}
