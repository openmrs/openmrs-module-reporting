/**
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.reporting.cohort.query.service;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.openmrs.api.context.Context;
import org.openmrs.module.reporting.ReportingConstants;
import org.openmrs.module.reporting.common.TestUtil;
import org.openmrs.test.BaseModuleContextSensitiveTest;
import org.openmrs.util.PrivilegeConstants;

import java.util.HashMap;
import java.util.Set;

import static org.junit.Assert.assertNotNull;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.assertNotAuthorized;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.authenticateWithheld;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.reportingPrivilegesPlus;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.resetAuthorization;

/**
 * Verifies that the privileges {@link CohortQueryService} declares are actually enforced. This service is
 * split between methods that read patient data, guarded by core's "Get Patients", and methods that run an
 * arbitrary query, guarded by "Run Reports"; both halves are covered here.
 */
public class CohortQueryServiceAuthorizationTest extends BaseModuleContextSensitiveTest {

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

	private CohortQueryService getService() {
		return Context.getService(CohortQueryService.class);
	}

	//***** PATIENT READS: GET PATIENTS *****

	@Test
	public void getPatientsWithGender_shouldRequireGetPatients() {
		authenticateWithheld(WITHHELD, ReportingConstants.PRIV_RUN_REPORTS, ReportingConstants.PRIV_MANAGE_REPORTS,
		    ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotAuthorized(() -> getService().getPatientsWithGender(true, true, false));
	}

	@Test
	public void getPatientsWithGender_shouldBeAllowedForGetPatients() {
		authenticateWithheld(WITHHELD, PrivilegeConstants.GET_PATIENTS);
		assertNotNull(getService().getPatientsWithGender(true, true, false));
	}

	@Test
	public void getPatientsHavingBirthAndDeath_shouldRequireGetPatients() {
		authenticateWithheld(WITHHELD, ReportingConstants.PRIV_RUN_REPORTS, ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotAuthorized(() -> getService().getPatientsHavingBirthAndDeath(null, null, null, null));
	}

	@Test
	public void getPatientsHavingEncounters_shouldRequireGetPatients() {
		authenticateWithheld(WITHHELD, ReportingConstants.PRIV_RUN_REPORTS, ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotAuthorized(() -> getService().getPatientsHavingEncounters(null, null, null, null, null, null, null));
	}

	//***** ARBITRARY QUERIES: RUN REPORTS *****

	@Test
	public void executeSqlQuery_shouldRequireRunReports() {
		// holding "Get Patients" is not enough: running an arbitrary query is a reporting capability
		authenticateWithheld(WITHHELD, PrivilegeConstants.GET_PATIENTS, ReportingConstants.PRIV_VIEW_REPORTS,
		    ReportingConstants.PRIV_MANAGE_REPORTS);
		assertNotAuthorized(() -> getService().executeSqlQuery("select patient_id from patient", new HashMap<>()));
	}

	@Test
	public void executeSqlQuery_shouldBeAllowedForRunReports() {
		authenticateWithheld(WITHHELD, ReportingConstants.PRIV_RUN_REPORTS);
		assertNotNull(getService().executeSqlQuery("select patient_id from patient", new HashMap<>()));
	}

	@Test
	public void getNamedParameters_shouldRequireRunReports() {
		authenticateWithheld(WITHHELD, PrivilegeConstants.GET_PATIENTS, ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotAuthorized(() -> getService().getNamedParameters("select patient_id from patient where gender = :g"));
	}

	// setCohortQueryDAO is deliberately left unguarded - it is Spring wiring rather than API - so there is
	// nothing to assert about it here. ServicePrivilegeConventionsTest is what records that exemption.
}
