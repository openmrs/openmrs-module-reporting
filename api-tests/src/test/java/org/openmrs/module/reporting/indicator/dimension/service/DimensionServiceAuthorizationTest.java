/**
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.reporting.indicator.dimension.service;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.openmrs.api.context.Context;
import org.openmrs.module.reporting.ReportingConstants;
import org.openmrs.module.reporting.cohort.definition.GenderCohortDefinition;
import org.openmrs.module.reporting.common.TestUtil;
import org.openmrs.module.reporting.evaluation.EvaluationContext;
import org.openmrs.module.reporting.indicator.dimension.CohortDefinitionDimension;
import org.openmrs.module.reporting.indicator.dimension.Dimension;
import org.openmrs.test.BaseModuleContextSensitiveTest;

import static org.junit.Assert.assertNotNull;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.assertNotAuthorized;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.authenticateWith;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.resetAuthorization;

/**
 * Verifies that the privilege {@link DimensionService} declares on saveDefinition, and the inherited
 * evaluate privilege, are actually enforced.
 */
public class DimensionServiceAuthorizationTest extends BaseModuleContextSensitiveTest {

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

	private DimensionService getService() {
		return Context.getService(DimensionService.class);
	}

	@Test
	public void saveDefinition_shouldRequireManageDimensionDefinitions() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS,
		    ReportingConstants.PRIV_MANAGE_DATA_SET_DEFINITIONS, ReportingConstants.PRIV_RUN_REPORTS,
		    ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotAuthorized(() -> getService().saveDefinition(newDimension()));
	}

	@Test
	public void saveDefinition_shouldBeAllowedForManageDimensionDefinitions() {
		// Saving any definition cascades through SerializedDefinitionPersister to
		// SerializedDefinitionService.saveDefinition, which requires Manage Report Definitions, so the
		// finer-grained privilege declared here is never sufficient on its own.
		authenticateWith(ReportingConstants.PRIV_MANAGE_DIMENSION_DEFINITIONS,
		    ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS);
		assertNotNull(getService().saveDefinition(newDimension()).getId());
	}

	@Test
	public void evaluate_shouldRequireRunReports() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_DIMENSION_DEFINITIONS, ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotAuthorized(() -> getService().evaluate(newDimension(), new EvaluationContext()));
	}

	@Test
	public void evaluate_shouldBeAllowedForRunReports() throws Exception {
		authenticateWith(ReportingConstants.PRIV_RUN_REPORTS);
		assertNotNull(getService().evaluate(newDimension(), new EvaluationContext()));
	}

	private Dimension newDimension() {
		CohortDefinitionDimension dimension = new CohortDefinitionDimension();
		dimension.setName("Authorization test dimension");
		GenderCohortDefinition females = new GenderCohortDefinition();
		females.setFemaleIncluded(true);
		dimension.addCohortDefinition("female", females, null);
		return dimension;
	}
}
