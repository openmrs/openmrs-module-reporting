/**
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.reporting.cohort.definition.service;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.openmrs.api.context.Context;
import org.openmrs.module.reporting.ReportingConstants;
import org.openmrs.module.reporting.cohort.definition.CohortDefinition;
import org.openmrs.module.reporting.cohort.definition.GenderCohortDefinition;
import org.openmrs.module.reporting.common.TestUtil;
import org.openmrs.module.reporting.evaluation.EvaluationContext;
import org.openmrs.test.BaseModuleContextSensitiveTest;
import org.openmrs.util.PrivilegeConstants;

import java.util.Set;

import static org.junit.Assert.assertNotNull;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.assertNotAuthorized;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.authenticateWithheld;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.reportingPrivilegesPlus;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.resetAuthorization;

/**
 * Verifies that the privileges {@link CohortDefinitionService} declares on the methods it overrides are
 * actually enforced. Unlike the other definition services, evaluating a cohort definition is guarded by
 * core's "Get Patients" rather than by "Run Reports", since what it returns is a list of patients.
 */
public class CohortDefinitionServiceAuthorizationTest extends BaseModuleContextSensitiveTest {

	protected static final String XML_DATASET_PATH = "org/openmrs/module/reporting/include/";

	protected static final String XML_REPORT_TEST_DATASET = "ReportTestDataset";

	/** "Get Patients" is under test here, so it must not be handed out with the other core privileges. */
	private static final Set<String> WITHHELD = reportingPrivilegesPlus(PrivilegeConstants.GET_PATIENTS);

	@Before
	public void setup() throws Exception {
		executeDataSet(XML_DATASET_PATH + new TestUtil().getTestDatasetFilename(XML_REPORT_TEST_DATASET));
	}

	@After
	public void restoreAuthorization() {
		resetAuthorization();
	}

	private CohortDefinitionService getService() {
		return Context.getService(CohortDefinitionService.class);
	}

	@Test
	public void saveDefinition_shouldRequireManageCohortDefinitions() {
		authenticateWithheld(WITHHELD, ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS,
		    ReportingConstants.PRIV_MANAGE_DATA_SET_DEFINITIONS, ReportingConstants.PRIV_RUN_REPORTS,
		    ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotAuthorized(() -> getService().saveDefinition(newDefinition()));
	}

	@Test
	public void saveDefinition_shouldBeAllowedForManageCohortDefinitions() {
		// Saving any definition cascades through SerializedDefinitionPersister to
		// SerializedDefinitionService.saveDefinition, which requires Manage Report Definitions, so the
		// finer-grained privilege declared here is never sufficient on its own.
		authenticateWithheld(WITHHELD, ReportingConstants.PRIV_MANAGE_COHORT_DEFINITIONS,
		    ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS);
		assertNotNull(getService().saveDefinition(newDefinition()).getId());
	}

	@Test
	public void evaluate_shouldRequireGetPatients() {
		authenticateWithheld(WITHHELD, ReportingConstants.PRIV_MANAGE_COHORT_DEFINITIONS,
		    ReportingConstants.PRIV_RUN_REPORTS, ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotAuthorized(() -> getService().evaluate(newDefinition(), new EvaluationContext()));
	}

	@Test
	public void evaluate_shouldBeAllowedForGetPatients() throws Exception {
		authenticateWithheld(WITHHELD, PrivilegeConstants.GET_PATIENTS);
		assertNotNull(getService().evaluate(newDefinition(), new EvaluationContext()));
	}

	@Test
	public void evaluateBypassingExclusionOfTestPatients_shouldRequireGetPatients() {
		authenticateWithheld(WITHHELD, ReportingConstants.PRIV_MANAGE_COHORT_DEFINITIONS,
		    ReportingConstants.PRIV_RUN_REPORTS, ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotAuthorized(() -> getService().evaluateBypassingExclusionOfTestPatients(newDefinition(),
		    new EvaluationContext()));
	}

	private CohortDefinition newDefinition() {
		GenderCohortDefinition definition = new GenderCohortDefinition();
		definition.setName("Authorization test cohort definition");
		definition.setFemaleIncluded(true);
		return definition;
	}
}
