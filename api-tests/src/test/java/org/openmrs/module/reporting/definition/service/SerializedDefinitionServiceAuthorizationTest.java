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
import org.openmrs.api.APIAuthenticationException;
import org.openmrs.api.APIException;
import org.openmrs.api.context.Context;
import org.openmrs.api.db.SerializedObject;
import org.openmrs.module.reporting.ReportingConstants;
import org.openmrs.module.reporting.cohort.definition.CohortDefinition;
import org.openmrs.module.reporting.cohort.definition.SqlCohortDefinition;
import org.openmrs.module.reporting.cohort.definition.service.CohortDefinitionService;
import org.openmrs.module.reporting.common.TestUtil;
import org.openmrs.module.reporting.dataset.definition.DataSetDefinition;
import org.openmrs.module.reporting.dataset.definition.SqlDataSetDefinition;
import org.openmrs.module.reporting.report.ReportDesign;
import org.openmrs.module.reporting.report.definition.ReportDefinition;
import org.openmrs.module.reporting.report.definition.service.ReportDefinitionService;
import org.openmrs.module.reporting.report.renderer.TsvReportRenderer;
import org.openmrs.module.reporting.report.service.ReportService;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.fail;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.assertNotAuthorized;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.assertNotAuthorizedBy;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.authenticateWith;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.resetAuthorization;

/**
 * Verifies that {@link SerializedDefinitionService} enforces the privileges of each definition's own service.
 * The data set definitions used here are governed by DataSetDefinitionService: reads need Run Reports or View
 * Reports, saves need Manage Data Set Definitions, and purges inherit Manage Report Definitions.
 */
public class SerializedDefinitionServiceAuthorizationTest extends BaseModuleContextSensitiveTest {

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

	private SerializedDefinitionService getService() {
		return Context.getService(SerializedDefinitionService.class);
	}

	/** The privilege checks are made by the implementation, at runtime, rather than by the annotations. */
	private void assertRejectedByDomainPrivilege(
	        org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.Invocation invocation) {
		assertNotAuthorizedBy(SerializedDefinitionServiceImpl.class, invocation);
	}

	//***** READS: THE DOMAIN'S READ PRIVILEGE *****

	@Test
	public void getDefinitionByUuid_shouldRequireTheDomainReadPrivilege() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS, ReportingConstants.PRIV_MANAGE_REPORTS);
		assertRejectedByDomainPrivilege(() -> getService().getDefinitionByUuid(DataSetDefinition.class, savedDefinitionUuid));
	}

	@Test
	public void getDefinitionByUuid_shouldBeAllowedForViewReports() {
		authenticateWith(ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotNull(getService().getDefinitionByUuid(DataSetDefinition.class, savedDefinitionUuid));
	}

	@Test
	public void getDefinitionByUuid_shouldBeAllowedForRunReports() {
		authenticateWith(ReportingConstants.PRIV_RUN_REPORTS);
		assertNotNull(getService().getDefinitionByUuid(DataSetDefinition.class, savedDefinitionUuid));
	}

	@Test
	public void getAllDefinitions_shouldRequireTheDomainReadPrivilege() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS, ReportingConstants.PRIV_MANAGE_REPORTS);
		assertRejectedByDomainPrivilege(() -> getService().getAllDefinitions(DataSetDefinition.class, true));
	}

	@Test
	public void getSerializedDefinitionByUuid_shouldRequireTheDomainReadPrivilege() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS, ReportingConstants.PRIV_MANAGE_REPORTS);
		assertRejectedByDomainPrivilege(() -> getService().getSerializedDefinitionByUuid(savedDefinitionUuid));
	}

	@Test
	public void getSerializedDefinitionByUuid_shouldBeAllowedForViewReports() {
		authenticateWith(ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotNull(getService().getSerializedDefinitionByUuid(savedDefinitionUuid));
	}

	//***** WRITES: THE DOMAIN'S WRITE PRIVILEGES *****

	@Test
	public void saveDefinition_shouldRequireTheDomainSavePrivilege() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS, ReportingConstants.PRIV_VIEW_REPORTS,
		    ReportingConstants.PRIV_RUN_REPORTS);
		assertRejectedByDomainPrivilege(() -> getService().saveDefinition(newDefinition()));
	}

	@Test
	public void saveDefinition_shouldBeAllowedForTheDomainSavePrivilege() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_DATA_SET_DEFINITIONS);
		assertNotNull(getService().saveDefinition(newDefinition()).getId());
	}

	/** The domain's specific privilege is enough on its own, through the domain service as well. */
	@Test
	public void cohortDefinitionService_saveDefinition_shouldBeAllowedForManageCohortDefinitionsAlone() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_COHORT_DEFINITIONS);
		SqlCohortDefinition definition = new SqlCohortDefinition("select patient_id from patient");
		definition.setName("Authorization test cohort definition");
		CohortDefinition saved = Context.getService(CohortDefinitionService.class).saveDefinition(definition);
		assertNotNull(saved.getId());
	}

	@Test
	public void purgeDefinitionByUuid_shouldRequireTheDomainPurgePrivilege() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_DATA_SET_DEFINITIONS, ReportingConstants.PRIV_VIEW_REPORTS,
		    ReportingConstants.PRIV_DELETE_REPORTS);
		assertRejectedByDomainPrivilege(() -> getService().purgeDefinition(savedDefinitionUuid));
	}

	@Test
	public void purgeDefinitionByUuid_shouldBeAllowedForTheDomainPurgePrivilege() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS, ReportingConstants.PRIV_VIEW_REPORTS);
		getService().purgeDefinition(savedDefinitionUuid);
		assertNull(getService().getDefinitionByUuid(DataSetDefinition.class, savedDefinitionUuid));
	}

	//***** REPORT DEFINITIONS ARE PURGED THROUGH REPORTDEFINITIONSERVICE *****

	@Test
	public void purgeDefinition_shouldRequireReportDefinitionServicePrivilegesForAReportDefinition() {
		ReportDefinition definition = savedReportDefinition();
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS, ReportingConstants.PRIV_VIEW_REPORTS);
		assertRejectedByDomainPrivilege(() -> getService().purgeDefinition(definition));
	}

	@Test
	public void purgeDefinition_shouldPurgeAReportDefinitionAndItsDesigns() {
		ReportDefinition definition = savedReportDefinition();
		String designUuid = savedDesign(definition);
		authenticateWith(ReportingConstants.PRIV_DELETE_REPORTS, ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS,
		    ReportingConstants.PRIV_VIEW_REPORTS);
		getService().purgeDefinition(definition);
		assertReportDefinitionPurged(definition.getUuid(), designUuid);
	}

	@Test
	public void purgeDefinitionByUuid_shouldRequireReportDefinitionServicePrivilegesForAReportDefinition() {
		String uuid = savedReportDefinition().getUuid();
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS, ReportingConstants.PRIV_VIEW_REPORTS);
		assertRejectedByDomainPrivilege(() -> getService().purgeDefinition(uuid));
	}

	@Test
	public void purgeDefinitionByUuid_shouldPurgeAReportDefinitionAndItsDesigns() {
		ReportDefinition definition = savedReportDefinition();
		String designUuid = savedDesign(definition);
		authenticateWith(ReportingConstants.PRIV_DELETE_REPORTS, ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS,
		    ReportingConstants.PRIV_VIEW_REPORTS);
		getService().purgeDefinition(definition.getUuid());
		assertReportDefinitionPurged(definition.getUuid(), designUuid);
	}

	//***** THE STORED DEFINITION, NOT THE ONE PASSED IN, DECIDES THE PRIVILEGES *****

	@Test
	public void purgeDefinition_shouldCheckTheStoredDefinitionsPrivileges() {
		ReportDefinition report = savedReportDefinition();
		SqlDataSetDefinition disguise = (SqlDataSetDefinition) newDefinition();
		disguise.setId(report.getId());
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS, ReportingConstants.PRIV_VIEW_REPORTS);
		assertRejectedByDomainPrivilege(() -> getService().purgeDefinition(disguise));
		assertNotNull(getService().getSerializedDefinitionByUuid(report.getUuid()));
	}

	/** Refused for everyone, the superuser running these tests included. */
	@Test
	public void saveDefinition_shouldRefuseToReplaceADefinitionOfAnotherType() {
		ReportDefinition report = savedReportDefinition();
		DataSetDefinition disguise = newDefinition();
		disguise.setId(report.getId());
		try {
			getService().saveDefinition(disguise);
			fail("expected saving a data set definition over a report definition to be refused");
		}
		catch (APIAuthenticationException e) {
			throw new AssertionError("expected a refusal, not an authorization failure", e);
		}
		catch (APIException e) {
			// expected
		}
	}

	@Test
	public void saveSerializedDefinition_shouldRequireThePrivilegeOfTheDefinitionItHolds() {
		String reportUuid = savedReportDefinition().getUuid();
		authenticateWith(ReportingConstants.PRIV_MANAGE_DATA_SET_DEFINITIONS, ReportingConstants.PRIV_VIEW_REPORTS);
		SerializedObject serialized = getService().getSerializedDefinitionByUuid(reportUuid);
		serialized.setType(DataSetDefinition.class.getName());
		assertRejectedByDomainPrivilege(() -> getService().saveSerializedDefinition(serialized));
	}

	private String savedDesign(ReportDefinition definition) {
		ReportDesign design = new ReportDesign();
		design.setName("Authorization test design");
		design.setReportDefinition(definition);
		design.setRendererType(TsvReportRenderer.class);
		String uuid = Context.getService(ReportService.class).saveReportDesign(design).getUuid();
		// the purge deletes designs in bulk, so one left in the session would be flushed back stale
		Context.flushSession();
		Context.clearSession();
		return uuid;
	}

	private void assertReportDefinitionPurged(String definitionUuid, String designUuid) {
		assertNull(getService().getSerializedDefinitionByUuid(definitionUuid));
		assertNull(Context.getService(ReportService.class).getReportDesignByUuid(designUuid));
	}

	private ReportDefinition savedReportDefinition() {
		ReportDefinition definition = new ReportDefinition();
		definition.setName("Authorization test report definition");
		return Context.getService(ReportDefinitionService.class).saveDefinition(definition);
	}

	//***** METHODS THAT SPAN EVERY DEFINITION TYPE: MANAGE REPORT DEFINITIONS *****

	@Test
	public void getSupportedDefinitionTypes_shouldRequireManageReportDefinitions() {
		authenticateWith(ReportingConstants.PRIV_VIEW_REPORTS, ReportingConstants.PRIV_RUN_REPORTS);
		assertNotAuthorized(() -> getService().getSupportedDefinitionTypes());
	}

	@Test
	public void getInvalidDefinitions_shouldRequireManageReportDefinitions() {
		authenticateWith(ReportingConstants.PRIV_VIEW_REPORTS, ReportingConstants.PRIV_RUN_REPORTS);
		assertNotAuthorized(() -> getService().getInvalidDefinitions(true));
	}

	@Test
	public void getInvalidDefinitions_shouldBeAllowedForManageReportDefinitions() {
		// checking a definition deserializes it, which loads any nested definitions through their own
		// services, so one of the read privileges is needed as well
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS, ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotNull(getService().getInvalidDefinitions(true));
	}

	private DataSetDefinition newDefinition() {
		SqlDataSetDefinition definition = new SqlDataSetDefinition();
		definition.setName("Authorization test serialized definition");
		definition.setSqlQuery("select count(*) from patient");
		return definition;
	}
}
