/**
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.reporting.definition.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.api.context.Context;
import org.openmrs.module.reporting.ReportingConstants;
import org.openmrs.module.reporting.common.TestUtil;
import org.openmrs.module.reporting.dataset.definition.DataSetDefinition;
import org.openmrs.module.reporting.dataset.definition.SqlDataSetDefinition;
import org.openmrs.module.reporting.dataset.definition.service.DataSetDefinitionService;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.assertNotAuthorized;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.authenticateWith;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.resetAuthorization;

/**
 * Verifies the privileges declared on {@link DefinitionService} itself, which every definition service in
 * this module inherits. One concrete service stands in for all of them, since the annotations under test
 * live on the base interface; the privileges the sub-interfaces override are covered by their own
 * *AuthorizationTest.
 */
public class DefinitionServiceAuthorizationTest extends BaseModuleContextSensitiveTest {

	protected static final String XML_DATASET_PATH = "org/openmrs/module/reporting/include/";

	protected static final String XML_REPORT_TEST_DATASET = "ReportTestDataset";

	private String savedDefinitionUuid;

	@BeforeEach
	public void setup() throws Exception {
		executeDataSet(XML_DATASET_PATH + new TestUtil().getTestDatasetFilename(XML_REPORT_TEST_DATASET));
		// saved as the superuser, so that the setup itself is not what the tests are measuring
		savedDefinitionUuid = getService().saveDefinition(newDefinition()).getUuid();
	}

	@AfterEach
	public void restoreAuthorization() {
		resetAuthorization();
	}

	private DataSetDefinitionService getService() {
		return Context.getService(DataSetDefinitionService.class);
	}

	//***** READS: RUN REPORTS OR VIEW REPORTS *****

	@Test
	public void getDefinitionByUuid_shouldRequireRunOrViewReports() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS, ReportingConstants.PRIV_MANAGE_REPORTS);
		assertNotAuthorized(() -> getService().getDefinitionByUuid(savedDefinitionUuid));
	}

	@Test
	public void getDefinitionByUuid_shouldBeAllowedForViewReports() {
		authenticateWith(ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotNull(getService().getDefinitionByUuid(savedDefinitionUuid));
	}

	@Test
	public void getDefinitionByUuid_shouldBeAllowedForRunReports() {
		authenticateWith(ReportingConstants.PRIV_RUN_REPORTS);
		assertNotNull(getService().getDefinitionByUuid(savedDefinitionUuid));
	}

	@Test
	public void getAllDefinitions_shouldBeAllowedForRunReports() {
		authenticateWith(ReportingConstants.PRIV_RUN_REPORTS);
		assertNotNull(getService().getAllDefinitions(true));
	}

	@Test
	public void getDefinitionByUuidAndType_shouldRequireRunOrViewReports() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS, ReportingConstants.PRIV_MANAGE_REPORTS);
		assertNotAuthorized(() -> getService().getDefinition(savedDefinitionUuid, SqlDataSetDefinition.class));
	}

	@Test
	public void getAllDefinitions_shouldRequireRunOrViewReports() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS, ReportingConstants.PRIV_MANAGE_REPORTS);
		assertNotAuthorized(() -> getService().getAllDefinitions(true));
	}

	@Test
	public void getAllDefinitions_shouldBeAllowedForViewReports() {
		authenticateWith(ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotNull(getService().getAllDefinitions(true));
	}

	@Test
	public void getAllDefinitionSummaries_shouldRequireRunOrViewReports() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS, ReportingConstants.PRIV_MANAGE_REPORTS);
		assertNotAuthorized(() -> getService().getAllDefinitionSummaries(true));
	}

	@Test
	public void getNumberOfDefinitions_shouldRequireRunOrViewReports() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS, ReportingConstants.PRIV_MANAGE_REPORTS);
		assertNotAuthorized(() -> getService().getNumberOfDefinitions(true));
	}

	@Test
	public void getDefinitionsByName_shouldRequireRunOrViewReports() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS, ReportingConstants.PRIV_MANAGE_REPORTS);
		assertNotAuthorized(() -> getService().getDefinitions("Authorization test", false));
	}

	@Test
	public void getDefinitionsByTag_shouldRequireRunOrViewReports() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS, ReportingConstants.PRIV_MANAGE_REPORTS);
		assertNotAuthorized(() -> getService().getDefinitionsByTag("anything"));
	}

	//***** READ BY ID: MANAGE REPORT DEFINITIONS *****

	/**
	 * getDefinition(Class, Integer) is the one read on this interface that is not gated on Run Reports or
	 * View Reports, so running or viewing reports allows looking a definition up by uuid but not by primary
	 * key.
	 */
	@Test
	public void getDefinitionByTypeAndId_shouldRequireManageReportDefinitions() {
		authenticateWith(ReportingConstants.PRIV_VIEW_REPORTS, ReportingConstants.PRIV_RUN_REPORTS);
		assertNotAuthorized(() -> getService().getDefinition(SqlDataSetDefinition.class, 1));
	}

	@Test
	public void getDefinitionByTypeAndId_shouldBeAllowedForManageReportDefinitions() {
		// the lookup cascades to SerializedDefinitionService, which also checks the data set definition read
		// privilege, Run Reports or View Reports
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS, ReportingConstants.PRIV_VIEW_REPORTS);
		// nothing with this id exists in the test dataset; what matters is that the call is not rejected
		assertNull(getService().getDefinition(SqlDataSetDefinition.class, 1));
	}

	//***** PURGE: MANAGE REPORT DEFINITIONS *****

	@Test
	public void purgeDefinition_shouldRequireManageReportDefinitions() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_DATA_SET_DEFINITIONS, ReportingConstants.PRIV_VIEW_REPORTS,
		    ReportingConstants.PRIV_RUN_REPORTS, ReportingConstants.PRIV_DELETE_REPORTS);
		DataSetDefinition definition = getService().getDefinitionByUuid(savedDefinitionUuid);
		assertNotNull(definition);
		assertNotAuthorized(() -> getService().purgeDefinition(definition));
	}

	@Test
	public void purgeDefinition_shouldBeAllowedForManageReportDefinitions() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS, ReportingConstants.PRIV_VIEW_REPORTS);
		DataSetDefinition definition = getService().getDefinitionByUuid(savedDefinitionUuid);
		assertNotNull(definition);
		getService().purgeDefinition(definition);
		assertNull(getService().getDefinitionByUuid(savedDefinitionUuid));
	}

	private DataSetDefinition newDefinition() {
		SqlDataSetDefinition definition = new SqlDataSetDefinition();
		definition.setName("Authorization test data set definition");
		definition.setSqlQuery("select count(*) from patient");
		return definition;
	}
}
