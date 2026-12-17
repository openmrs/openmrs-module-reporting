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

import org.openmrs.api.APIException;
import org.openmrs.api.context.Context;
import org.openmrs.api.db.SerializedObject;
import org.openmrs.api.db.SerializedObjectDAO;
import org.openmrs.module.reporting.common.ObjectUtil;
import org.openmrs.module.reporting.definition.DefinitionSummary;
import org.openmrs.module.reporting.definition.service.BaseDefinitionService;
import org.openmrs.module.reporting.definition.service.DefinitionService;
import org.openmrs.module.reporting.definition.service.SerializedDefinitionService;
import org.openmrs.module.reporting.evaluation.Definition;
import org.openmrs.module.reporting.evaluation.EvaluationContext;
import org.openmrs.module.reporting.evaluation.EvaluationException;
import org.openmrs.module.reporting.evaluation.EvaluationUtil;
import org.openmrs.module.reporting.evaluation.parameter.Mapped;
import org.openmrs.module.reporting.evaluation.parameter.Parameter;
import org.openmrs.module.reporting.report.ReportData;
import org.openmrs.module.reporting.report.ReportRequest;
import org.openmrs.module.reporting.report.definition.PeriodIndicatorReportDefinition;
import org.openmrs.module.reporting.report.definition.ReportDefinition;
import org.openmrs.module.reporting.report.service.ReportService;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * Base Implementation of the ReportService API
 */
public class ReportDefinitionServiceImpl extends BaseDefinitionService<ReportDefinition> implements ReportDefinitionService {

	private SerializedObjectDAO serializedObjectDAO;

	/**
	 * @see DefinitionService#getDefinitionType()
	 */
	public Class<ReportDefinition> getDefinitionType() {
		return ReportDefinition.class;
	}
	
	/**
	 * @see DefinitionService#getDefinitionTypes()
	 */
	public List<Class<? extends ReportDefinition>> getDefinitionTypes() {
		List<Class<? extends ReportDefinition>> ret = new ArrayList<Class<? extends ReportDefinition>>();
		ret.add(ReportDefinition.class);
		ret.add(PeriodIndicatorReportDefinition.class);
		return ret;
	}
	
	/**
	 * @see ReportDefinitionService#getDefinition(Integer)
	 */
	@Transactional(readOnly=true)
	public ReportDefinition getDefinition(Integer id) {
		return getService().getDefinition(ReportDefinition.class, id);
	}

	/**
	 * @see DefinitionService#getDefinition(Class, Integer)
	 */
	@Transactional(readOnly=true)
	public <D extends ReportDefinition> D getDefinition(Class<D> type, Integer id) throws APIException {
		return getService().getDefinition(type, id);
	}
	
	/**
	 * @see DefinitionService#getDefinitionByUuid(String)
	 */
	@Transactional(readOnly=true)
	public ReportDefinition getDefinitionByUuid(String uuid) throws APIException {
		return getService().getDefinitionByUuid(ReportDefinition.class, uuid);
	}
	
	/**
	 * @see DefinitionService#getAllDefinitions(boolean)
	 */
	@Transactional(readOnly=true)
	public List<ReportDefinition> getAllDefinitions(boolean includeRetired) {
		return getService().getAllDefinitions(ReportDefinition.class, includeRetired);
	}
	
	/**
	 * 
	 * @see BaseDefinitionService#getAllDefinitionSummaries(boolean)
	 */
	@Transactional(readOnly=true)
	public List<DefinitionSummary> getAllDefinitionSummaries(boolean includeRetired) {
	    return getService().getAllDefinitionSummaries(ReportDefinition.class, includeRetired);
	}
	
	/**
	 * @see DefinitionService#getNumberOfDefinitions(boolean)
	 */
	@Transactional(readOnly=true)
	public int getNumberOfDefinitions(boolean includeRetired) {
		return getService().getNumberOfDefinitions(ReportDefinition.class, includeRetired);
	}

	/**
	 * @see DefinitionService#getDefinitions(String, boolean)
	 */
	@Transactional(readOnly=true)
	public List<ReportDefinition> getDefinitions(String name, boolean exactMatchOnly) {
		return getService().getDefinitions(ReportDefinition.class, name, exactMatchOnly);
	}

	/**
	 * @see DefinitionService#saveDefinition(Definition)
	 */
	@Transactional
	public <D extends ReportDefinition> D saveDefinition(D definition) throws APIException {
		return getService().saveDefinition(definition);
	}
	
	/**
	 * @see DefinitionService#purgeDefinition(Definition)
	 * @should purge report designs
	 */
	@Override
	@Transactional
	public void purgeDefinition(ReportDefinition definition) {
		purgeDefinition(definition.getUuid());
	}

	/**
	 * Purges by uuid so that the cascade needs only the privileges this method itself requires: the bulk
	 * purges of the definition's requests and designs read nothing. The serialized definition is removed
	 * through the DAO because SerializedDefinitionService delegates report-definition purges here.
	 * @see ReportDefinitionService#purgeDefinition(String)
	 */
	@Override
	@Transactional
	public void purgeDefinition(String uuid) {
		ReportService reportService = Context.getService(ReportService.class);
		reportService.purgeReportRequestsForReportDefinition(uuid);
		reportService.purgeReportDesignsForReportDefinition(uuid);

		SerializedObject serializedDefinition = serializedObjectDAO.getSerializedObjectByUuid(uuid);
		serializedObjectDAO.purgeObject(serializedDefinition.getId());
	}

	public void setSerializedObjectDAO(SerializedObjectDAO serializedObjectDAO) {
		this.serializedObjectDAO = serializedObjectDAO;
	}

	/** 
	 * @see ReportDefinitionService#evaluate(Mapped, EvaluationContext)
	 */
	@Override
	public ReportData evaluate(Mapped<? extends ReportDefinition> definition, EvaluationContext context) throws EvaluationException {
		return (ReportData) super.evaluate(definition, context);
	}
	
	/**
	 * @see ReportDefinitionService#evaluate(ReportDefinition, EvaluationContext)
	 */
	@SuppressWarnings("unchecked")
	public ReportData evaluate(ReportDefinition definition, EvaluationContext context) throws EvaluationException {
		context = ObjectUtil.nvl(context, new EvaluationContext());
		applyDefaultValues(definition, context);
		return (ReportData) super.evaluate(definition, context);
	}

	/**
	 * Gives each parameter of the report that has no value in the context its default value, evaluating a default
	 * such as ${start_of_today} or ${endDate-364d} against the context. Defaults are applied again while any resolves,
	 * so that one default can refer to another whatever their order. A default that refers to a value the context does
	 * not have leaves the parameter without a value.
	 *
	 * @param definition the report whose parameter defaults are applied
	 * @param context the context the report is evaluated in, which receives the default values
	 */
	private void applyDefaultValues(ReportDefinition definition, EvaluationContext context) {
		boolean resolved = true;
		while (resolved) {
			resolved = false;
			for (Parameter parameter : definition.getParameters()) {
				Object value = parameter.getDefaultValue();
				if (value == null || context.getParameterValue(parameter.getName()) != null) {
					continue;
				}
				if (value instanceof String && EvaluationUtil.isExpression((String) value)) {
					String expression = (String) value;
					value = EvaluationUtil.evaluateExpression(expression, context);
					if (EvaluationUtil.stripExpression(expression).equals(value)) {
						continue;
					}
				}
				context.addParameterValue(parameter.getName(), value);
				resolved = true;
			}
		}
	}
	
	/**
	 * Utility method that returns the SerializedDefinitionService
	 */
	protected SerializedDefinitionService getService() {
		return Context.getService(SerializedDefinitionService.class);
	}
}