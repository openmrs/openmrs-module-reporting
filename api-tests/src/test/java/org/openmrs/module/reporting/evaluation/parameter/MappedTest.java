/**
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.reporting.evaluation.parameter;

import org.junit.Test;
import org.openmrs.module.reporting.report.definition.ReportDefinition;

import java.util.Date;
import java.util.HashMap;
import java.util.Map;

import static org.hamcrest.Matchers.is;
import static org.junit.Assert.assertThat;

public class MappedTest {

	private final ReportDefinition reportDefinition = new ReportDefinition();

	@Test
	public void equals_shouldBeTrueWhenBothMapAParameterToNull() {
		assertThat(mapEndDateTo(null).equals(mapEndDateTo(null)), is(true));
	}

	@Test
	public void equals_shouldBeFalseWhenOnlyOneMapsAParameterToNull() {
		assertThat(mapEndDateTo(null).equals(mapEndDateTo(new Date())), is(false));
		assertThat(mapEndDateTo(new Date()).equals(mapEndDateTo(null)), is(false));
	}

	private Mapped<ReportDefinition> mapEndDateTo(Object value) {
		Map<String, Object> mappings = new HashMap<String, Object>();
		mappings.put("endDate", value);
		return new Mapped<ReportDefinition>(reportDefinition, mappings);
	}
}
