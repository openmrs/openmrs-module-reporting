/**
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.reporting.report.definition.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.openmrs.api.context.Context;
import org.openmrs.module.reporting.ReportingConstants;
import org.openmrs.module.reporting.common.TestUtil;
import org.openmrs.module.reporting.dataset.definition.SqlDataSetDefinition;
import org.openmrs.module.reporting.evaluation.EvaluationContext;
import org.openmrs.module.reporting.evaluation.parameter.Mapped;
import org.openmrs.module.reporting.report.ReportDesign;
import org.openmrs.module.reporting.report.ReportDesignResource;
import org.openmrs.module.reporting.report.ReportProcessorConfiguration;
import org.openmrs.module.reporting.report.ReportRequest;
import org.openmrs.module.reporting.report.ReportRequest.Priority;
import org.openmrs.module.reporting.report.definition.ReportDefinition;
import org.openmrs.module.reporting.report.processor.LoggingReportProcessor;
import org.openmrs.module.reporting.report.renderer.RenderingMode;
import org.openmrs.module.reporting.report.renderer.TsvReportRenderer;
import org.openmrs.module.reporting.report.service.ReportService;
import org.openmrs.test.jupiter.BaseModuleContextSensitiveTest;
import org.openmrs.util.PrivilegeConstants;

import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.assertNotAuthorized;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.authenticateWith;
import static org.openmrs.module.reporting.test.ReportingAuthorizationTestUtils.resetAuthorization;

/**
 * Verifies that the privileges {@link ReportDefinitionService} declares on the methods it overrides are
 * actually enforced.
 */
public class ReportDefinitionServiceAuthorizationTest extends BaseModuleContextSensitiveTest {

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

	private ReportDefinitionService getService() {
		return Context.getService(ReportDefinitionService.class);
	}

	@Test
	public void saveDefinition_shouldRequireManageReportDefinitions() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_DATA_SET_DEFINITIONS, ReportingConstants.PRIV_MANAGE_REPORTS,
		    ReportingConstants.PRIV_RUN_REPORTS, ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotAuthorized(() -> getService().saveDefinition(newDefinition()));
	}

	@Test
	public void saveDefinition_shouldBeAllowedForManageReportDefinitions() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS);
		assertNotNull(getService().saveDefinition(newDefinition()).getId());
	}

	@Test
	public void getDefinition_shouldRequireRunOrViewReports() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS, ReportingConstants.PRIV_MANAGE_REPORTS);
		assertNotAuthorized(() -> getService().getDefinition(1));
	}

	@Test
	public void getDefinition_shouldBeAllowedForViewReports() {
		authenticateWith(ReportingConstants.PRIV_VIEW_REPORTS);
		// nothing with this id exists in the test dataset; what matters is that the call is not rejected
		assertNull(getService().getDefinition(1));
	}

	@Test
	public void evaluate_shouldRequireRunReports() {
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS, ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotAuthorized(() -> getService().evaluate(newDefinition(), new EvaluationContext()));
	}

	@Test
	public void evaluate_shouldBeAllowedForRunReports() throws Exception {
		authenticateWith(ReportingConstants.PRIV_RUN_REPORTS);
		assertNotNull(getService().evaluate(newDefinition(), new EvaluationContext()));
	}

	//***** PURGE: DELETE REPORTS AND MANAGE REPORT DEFINITIONS *****

	@Test
	public void purgeDefinition_shouldRequireDeleteReports() {
		PurgeFixture fixture = new PurgeFixture();
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS, ReportingConstants.PRIV_MANAGE_REPORTS,
		    ReportingConstants.PRIV_MANAGE_REPORT_DESIGNS, ReportingConstants.PRIV_RUN_REPORTS,
		    ReportingConstants.PRIV_VIEW_REPORTS);
		ReportDefinition definition = getService().getDefinitionByUuid(fixture.definitionUuid);
		assertNotAuthorized(() -> getService().purgeDefinition(definition));
	}

	@Test
	public void purgeDefinition_shouldRequireManageReportDefinitions() {
		PurgeFixture fixture = new PurgeFixture();
		authenticateWith(ReportingConstants.PRIV_DELETE_REPORTS, ReportingConstants.PRIV_MANAGE_REPORTS,
		    ReportingConstants.PRIV_MANAGE_REPORT_DESIGNS, ReportingConstants.PRIV_RUN_REPORTS,
		    ReportingConstants.PRIV_VIEW_REPORTS);
		ReportDefinition definition = getService().getDefinitionByUuid(fixture.definitionUuid);
		assertNotAuthorized(() -> getService().purgeDefinition(definition));
	}

	@Test
	public void purgeDefinition_shouldPurgeRequestsAndDesignsForDeleteReportsAndManageReportDefinitions() {
		PurgeFixture fixture = new PurgeFixture();
		ReportDefinition definition = getService().getDefinitionByUuid(fixture.definitionUuid);
		authenticateWith(ReportingConstants.PRIV_DELETE_REPORTS, ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS);
		getService().purgeDefinition(definition);
		fixture.assertPurged();
	}

	@Test
	public void purgeDefinitionByUuid_shouldRequireDeleteReports() {
		PurgeFixture fixture = new PurgeFixture();
		authenticateWith(ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS, ReportingConstants.PRIV_MANAGE_REPORTS,
		    ReportingConstants.PRIV_MANAGE_REPORT_DESIGNS, ReportingConstants.PRIV_RUN_REPORTS,
		    ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotAuthorized(() -> getService().purgeDefinition(fixture.definitionUuid));
	}

	@Test
	public void purgeDefinitionByUuid_shouldRequireManageReportDefinitions() {
		PurgeFixture fixture = new PurgeFixture();
		authenticateWith(ReportingConstants.PRIV_DELETE_REPORTS, ReportingConstants.PRIV_MANAGE_REPORTS,
		    ReportingConstants.PRIV_MANAGE_REPORT_DESIGNS, ReportingConstants.PRIV_RUN_REPORTS,
		    ReportingConstants.PRIV_VIEW_REPORTS);
		assertNotAuthorized(() -> getService().purgeDefinition(fixture.definitionUuid));
	}

	@Test
	public void purgeDefinitionByUuid_shouldPurgeRequestsAndDesignsForDeleteReportsAndManageReportDefinitions() {
		PurgeFixture fixture = new PurgeFixture();
		authenticateWith(ReportingConstants.PRIV_DELETE_REPORTS, ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS);
		getService().purgeDefinition(fixture.definitionUuid);
		fixture.assertPurged();
	}

	@Test
	public void purgeDefinitionByUuid_shouldPurgeADefinitionThatCannotBeDeserialized() {
		PurgeFixture fixture = new PurgeFixture();
		Context.getAdministrationService().executeSQL(
		    "update serialized_object set serialized_data = 'not a definition' where uuid = '" + fixture.definitionUuid
		            + "'", false);
		authenticateWith(ReportingConstants.PRIV_DELETE_REPORTS, ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS);
		getService().purgeDefinition(fixture.definitionUuid);
		fixture.assertPurged();
	}

	/**
	 * A definition with a queued report request and a report design, which has a resource and a processor
	 * configuration, so that a purge has to cascade through all of them. Created as the superuser, so construct
	 * it before authenticating as a restricted user.
	 */
	private class PurgeFixture {

		final String definitionUuid;

		final String requestUuid;

		final String designUuid;

		final String resourceUuid;

		final String processorUuid;

		PurgeFixture() {
			ReportDefinition definition = getService().saveDefinition(newDefinition());
			ReportService reportService = Context.getService(ReportService.class);
			RenderingMode mode = new RenderingMode(new TsvReportRenderer(), "TSV", null, 100);
			ReportRequest request = reportService.queueReport(new ReportRequest(new Mapped<>(definition, null), null, mode,
			        Priority.NORMAL, null));

			ReportDesign design = new ReportDesign();
			design.setName("Authorization test design");
			design.setReportDefinition(definition);
			design.setRendererType(TsvReportRenderer.class);
			ReportDesignResource resource = new ReportDesignResource();
			resource.setName("template");
			resource.setContents("template".getBytes());
			resource.setReportDesign(design);
			design.addResource(resource);
			ReportProcessorConfiguration processor = new ReportProcessorConfiguration("Authorization test processor",
			        LoggingReportProcessor.class, new Properties(), true, true);
			design.addReportProcessor(processor);
			reportService.saveReportDesign(design);

			definitionUuid = definition.getUuid();
			requestUuid = request.getUuid();
			designUuid = design.getUuid();
			resourceUuid = resource.getUuid();
			processorUuid = processor.getUuid();

			// the purge deletes in bulk, so a request left in the session would be flushed back stale
			Context.flushSession();
			Context.clearSession();
		}

		void assertPurged() {
			Context.addProxyPrivilege(ReportingConstants.PRIV_VIEW_REPORTS);
			Context.addProxyPrivilege(PrivilegeConstants.SQL_LEVEL_ACCESS);
			try {
				ReportService reportService = Context.getService(ReportService.class);
				assertNull(getService().getDefinitionByUuid(definitionUuid));
				assertNull(reportService.getReportRequestByUuid(requestUuid));
				assertNull(reportService.getReportDesignByUuid(designUuid));
				assertNull(reportService.getReportProcessorConfigurationByUuid(processorUuid));
				assertTrue(Context.getAdministrationService().executeSQL(
				    "select 1 from reporting_report_design_resource where uuid = '" + resourceUuid + "'", true).isEmpty());
			}
			finally {
				Context.removeProxyPrivilege(ReportingConstants.PRIV_VIEW_REPORTS);
				Context.removeProxyPrivilege(PrivilegeConstants.SQL_LEVEL_ACCESS);
			}
		}
	}

	private ReportDefinition newDefinition() {
		ReportDefinition definition = new ReportDefinition();
		definition.setName("Authorization test report definition");
		SqlDataSetDefinition dsd = new SqlDataSetDefinition();
		dsd.setSqlQuery("select count(*) from patient");
		definition.addDataSetDefinition("patients", dsd, null);
		return definition;
	}
}
