/**
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.reporting.report.definition.evaluator;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.openmrs.Cohort;
import org.openmrs.annotation.Handler;
import org.openmrs.module.reporting.cohort.definition.util.CohortFilter;
import org.openmrs.module.reporting.common.ObjectUtil;
import org.openmrs.module.reporting.dataset.DataSet;
import org.openmrs.module.reporting.dataset.definition.DataSetDefinition;
import org.openmrs.module.reporting.dataset.definition.service.DataSetDefinitionService;
import org.openmrs.module.reporting.evaluation.EvaluationContext;
import org.openmrs.module.reporting.evaluation.EvaluationException;
import org.openmrs.module.reporting.evaluation.EvaluationUtil;
import org.openmrs.module.reporting.evaluation.parameter.Mapped;
import org.openmrs.module.reporting.evaluation.parameter.Parameter;
import org.openmrs.module.reporting.evaluation.parameter.ParameterException;
import org.openmrs.module.reporting.report.ReportData;
import org.openmrs.module.reporting.report.definition.ReportDefinition;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Collections;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The default implementation of a {@link ReportDefinitionEvaluator} that
 * returns ReportData that contains a single DataSet for each DataSetDefinition
 * that is configured within it
 */
@Handler(supports={ReportDefinition.class})
public class DefaultReportDefinitionEvaluator implements ReportDefinitionEvaluator {

	private static final Pattern EXPRESSION = Pattern.compile("\\$\\{([^}]*)\\}");

	protected Log log = LogFactory.getLog(this.getClass());

	@Autowired
	DataSetDefinitionService dataSetDefinitionService;

	/**
	 * Default Constructor
	 */
	public DefaultReportDefinitionEvaluator() { }

	/**
	 * Evaluates each DataSetDefinition defined in the ReportDefinition and returns these within ReportData
	 * @see ReportDefinitionEvaluator#evaluate(ReportDefinition, EvaluationContext)
	 */
	@Override
	public ReportData evaluate(ReportDefinition reportDefinition, EvaluationContext context) throws EvaluationException {

		log.debug("Evaluating report: " + reportDefinition + "(" + context.getParameterValues() + ")");

		context = applyExpressionDefaults(reportDefinition, ObjectUtil.nvl(context, new EvaluationContext()));
		ReportData data = new ReportData(reportDefinition, context);

		// We do this first so that we do not clear the cache between data sets if not necessary
		EvaluationContext dataSetContext = context.shallowCopy();
		try {
			if (reportDefinition.getBaseCohortDefinition() != null) {
				Cohort newCohort = CohortFilter.filter(dataSetContext, reportDefinition.getBaseCohortDefinition());
				dataSetContext.setBaseCohort(newCohort);
			}
		}
		catch (Exception ex) {
			throw new EvaluationException("baseCohort", ex);
		}

		Map<String, Mapped<? extends DataSetDefinition>> dataSetDefinitions = reportDefinition.getDataSetDefinitions();
		if (dataSetDefinitions != null) {
			for (String key : dataSetDefinitions.keySet()) {
				Mapped<? extends DataSetDefinition> mappedDataSetDefinition = dataSetDefinitions.get(key);
				EvaluationContext childContext = EvaluationContext.cloneForChild(dataSetContext, mappedDataSetDefinition);
				try {
					DataSet ds = dataSetDefinitionService.evaluate(mappedDataSetDefinition.getParameterizable(), childContext);
					data.getDataSets().put(key, ds);
				}
				catch (Exception ex) {
					throw new EvaluationException("data set '" + key + "'", ex);
				}
			}
		}
		
		return data;
	}

	private EvaluationContext applyExpressionDefaults(ReportDefinition reportDefinition, EvaluationContext context) {
		Map<String, String> pending = new LinkedHashMap<String, String>();
		Set<String> known = new HashSet<String>(context.getParameterValues().keySet());
		known.addAll(context.getContextValues().keySet());
		for (Parameter parameter : reportDefinition.getParameters()) {
			known.add(parameter.getName());
			// Null counts as no value: reportingrest passes every parameter, null included.
			if (EvaluationUtil.isExpressionDefault(parameter) && context.getParameterValue(parameter.getName()) == null) {
				pending.put(parameter.getName(), (String) parameter.getDefaultValue());
			}
		}
		if (pending.isEmpty()) {
			return context;
		}
		for (Map.Entry<String, String> entry : pending.entrySet()) {
			Set<String> unknown = referencedNames(entry.getValue());
			unknown.removeAll(known);
			if (!unknown.isEmpty()) {
				throw new ParameterException("The default of report parameter " + entry.getKey() + ", " + entry.getValue()
				        + ", refers to " + unknown + ", which is neither a report parameter nor a context value");
			}
		}
		EvaluationContext withDefaults = context.shallowCopy();
		boolean progress = true;
		while (progress && !pending.isEmpty()) {
			progress = false;
			for (Iterator<Map.Entry<String, String>> i = pending.entrySet().iterator(); i.hasNext();) {
				Map.Entry<String, String> entry = i.next();
				if (!Collections.disjoint(referencedNames(entry.getValue()), pending.keySet())) {
					continue;
				}
				Parameter parameter = reportDefinition.getParameter(entry.getKey());
				Object value = EvaluationUtil.evaluateExpression(entry.getValue(), withDefaults);
				if (EvaluationUtil.stripExpression(entry.getValue()).equals(value)) {
					value = null;
				}
				if (value != null && parameter.getCollectionType() == null && !parameter.getType().isInstance(value)) {
					throw new ParameterException("The default of report parameter " + entry.getKey() + ", "
					        + entry.getValue() + ", gives a " + value.getClass().getName() + ", not a "
					        + parameter.getType().getName());
				}
				withDefaults.addParameterValue(entry.getKey(), value);
				i.remove();
				progress = true;
			}
		}
		if (!pending.isEmpty()) {
			throw new ParameterException("The defaults of report parameters " + pending.keySet() + " refer to each other");
		}
		return withDefaults;
	}

	private static Set<String> referencedNames(String expression) {
		Set<String> names = new HashSet<String>();
		Matcher matcher = EXPRESSION.matcher(expression);
		while (matcher.find()) {
			String unformatted = matcher.group(1).split(EvaluationUtil.FORMAT_SEPARATOR, 2)[0];
			names.add(EvaluationUtil.parseParameterNameFromExpression(unformatted).trim());
		}
		return names;
	}
}
