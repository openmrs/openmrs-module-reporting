/**
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.reporting.indicator.service;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.openmrs.api.context.Context;
import org.openmrs.module.reporting.ReportingConstants;
import org.openmrs.module.reporting.cohort.definition.GenderCohortDefinition;
import org.openmrs.module.reporting.common.TestUtil;
import org.openmrs.module.reporting.evaluation.EvaluationContext;
import org.openmrs.module.reporting.evaluation.parameter.Mapped;
import org.openmrs.module.reporting.indicator.CohortIndicator;
import org.openmrs.module.reporting.indicator.Indicator;
import org.openmrs.test.BaseModuleContextSensitiveTest;

import static org.junit.Assert.assertNotNull;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.assertNotAuthorized;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.authenticateWith;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.resetAuthorization;

/**
 * Verifies that the privileges {@link IndicatorService} declares on the methods it overrides are actually
 * enforced.
 */
public class IndicatorServiceAuthorizationTest extends BaseModuleContextSensitiveTest {

	protected static final String XML_DATASET_PATH = "org/openmrs/module/reporting/include/";

	protected static final String XML_REPORT_TEST_DATASET = "ReportTestDataset";

	@Before
	public void setup() throws Exception {
		executeDataSet(XML_DATASET_PATH + new TestUtil().getTestDatasetFilename(XML_REPORT_TEST_DATASET));
	}

	@After
	public void restoreAuthorization() {
		resetAuthorization();
	}

	private IndicatorService getService() {
		return Context.getService(IndicatorService.class);
	}

	@Test
	public void saveDefinition_shouldRequireManageIndicatorDefinitions() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS,
		    ReportingConstants.PRIV_MANAGE_DATA_SET_DEFINITIONS, ReportingConstants.PRIV_RUN_REPORTS,
		    ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotAuthorized(() -> getService().saveDefinition(newIndicator()));
	}

	@Test
	public void saveDefinition_shouldBeAllowedForManageIndicatorDefinitions() {
		// Saving any definition cascades through SerializedDefinitionPersister to
		// SerializedDefinitionService.saveDefinition, which requires Manage Report Definitions, so the
		// finer-grained privilege declared here is never sufficient on its own.
		authenticateWith(ReportingConstants.PRIV_MANAGE_INDICATOR_DEFINITIONS,
		    ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS);
		assertNotNull(getService().saveDefinition(newIndicator()).getId());
	}

	@Test
	public void evaluate_shouldRequireRunReports() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_INDICATOR_DEFINITIONS, ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotAuthorized(() -> getService().evaluate(newIndicator(), new EvaluationContext()));
	}

	@Test
	public void evaluate_shouldBeAllowedForRunReports() throws Exception {
		authenticateWith(ReportingConstants.PRIV_RUN_REPORTS);
		assertNotNull(getService().evaluate(newIndicator(), new EvaluationContext()));
	}

	private Indicator newIndicator() {
		GenderCohortDefinition females = new GenderCohortDefinition();
		females.setFemaleIncluded(true);
		return CohortIndicator.newCountIndicator("Authorization test indicator", new Mapped<>(females, null), null);
	}
}
