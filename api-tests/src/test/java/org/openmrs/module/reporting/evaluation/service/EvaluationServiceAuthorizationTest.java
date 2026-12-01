/**
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.reporting.evaluation.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.Person;
import org.openmrs.api.context.Context;
import org.openmrs.module.reporting.ReportingConstants;
import org.openmrs.module.reporting.common.TestUtil;
import org.openmrs.module.reporting.evaluation.EvaluationContext;
import org.openmrs.module.reporting.evaluation.querybuilder.HqlQueryBuilder;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.assertNotAuthorized;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.authenticateWith;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.resetAuthorization;

/**
 * Verifies that the "Run Reports" privilege {@link EvaluationService} declares is actually enforced. This
 * service executes whatever query a {@code QueryBuilder} describes, so it must not be reachable by a report
 * consumer holding only "View Reports".
 */
public class EvaluationServiceAuthorizationTest extends BaseModuleContextSensitiveTest {

	protected static final String XML_DATASET_PATH = "org/openmrs/module/reporting/include/";

	protected static final String XML_REPORT_TEST_DATASET = "ReportTestDataset";

	@BeforeEach
	public void setup() throws Exception {
		executeDataSet(XML_DATASET_PATH + new TestUtil().getTestDatasetFilename(XML_REPORT_TEST_DATASET));
	}

	@AfterEach
	public void restoreAuthorization() {
		resetAuthorization();
	}

	private EvaluationService getService() {
		return Context.getService(EvaluationService.class);
	}

	@Test
	public void getColumns_shouldRequireRunReports() {
		authenticateWith(ReportingConstants.PRIV_VIEW_REPORTS, ReportingConstants.PRIV_MANAGE_REPORTS);
		assertNotAuthorized(() -> getService().getColumns(newQueryBuilder()));
	}

	@Test
	public void getColumns_shouldBeAllowedForRunReports() {
		authenticateWith(ReportingConstants.PRIV_RUN_REPORTS);
		assertNotNull(getService().getColumns(newQueryBuilder()));
	}

	@Test
	public void evaluateToList_shouldRequireRunReports() {
		authenticateWith(ReportingConstants.PRIV_VIEW_REPORTS, ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS);
		assertNotAuthorized(() -> getService().evaluateToList(newQueryBuilder(), new EvaluationContext()));
	}

	@Test
	public void evaluateToList_shouldBeAllowedForRunReports() {
		authenticateWith(ReportingConstants.PRIV_RUN_REPORTS);
		assertNotNull(getService().evaluateToList(newQueryBuilder(), new EvaluationContext()));
	}

	@Test
	public void evaluateToMap_shouldRequireRunReports() {
		authenticateWith(ReportingConstants.PRIV_VIEW_REPORTS, ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS);
		assertNotAuthorized(() -> getService().evaluateToMap(newQueryBuilder(), Integer.class, String.class,
		    new EvaluationContext()));
	}

	private HqlQueryBuilder newQueryBuilder() {
		return new HqlQueryBuilder().select("personId", "gender").from(Person.class);
	}
}
