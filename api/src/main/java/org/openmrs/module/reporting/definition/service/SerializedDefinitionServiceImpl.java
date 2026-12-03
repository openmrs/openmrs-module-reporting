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

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.openmrs.OpenmrsObject;
import org.openmrs.annotation.Authorized;
import org.openmrs.api.APIAuthenticationException;
import org.openmrs.api.APIException;
import org.openmrs.api.context.Context;
import org.openmrs.api.db.SerializedObject;
import org.openmrs.api.db.SerializedObjectDAO;
import org.openmrs.api.impl.BaseOpenmrsService;
import org.openmrs.module.reporting.ExceptionUtil;
import org.openmrs.module.reporting.ReportingConstants;
import org.openmrs.module.reporting.definition.DefinitionContext;
import org.openmrs.module.reporting.definition.DefinitionSummary;
import org.openmrs.module.reporting.evaluation.Definition;
import org.openmrs.module.reporting.report.definition.ReportDefinition;
import org.openmrs.module.reporting.report.definition.service.ReportDefinitionService;
import org.openmrs.serialization.OpenmrsSerializer;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.ClassUtils;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;

/**
 *  Base Implementation of the ReportingService API
 */
@Transactional
public class SerializedDefinitionServiceImpl extends BaseOpenmrsService implements SerializedDefinitionService {
	
	protected static Log log = LogFactory.getLog(SerializedDefinitionServiceImpl.class);
	
    //****************
    // Constructor
    //****************
	public SerializedDefinitionServiceImpl() { }
	
    //****************
    // Properties
    //****************
	
	private SerializedObjectDAO dao = null;
	private OpenmrsSerializer serializer = null;
	
    /**
     * @return the dao
     */
    public SerializedObjectDAO getDao() {
    	return dao;
    }

    /**
     * @param dao the dao to set
     */
    public void setDao(SerializedObjectDAO dao) {
    	this.dao = dao;
    }
    
    /**
     * @return the serializer
     */
    public OpenmrsSerializer getSerializer() {
    	return serializer;
    }
	
    /**
     * @param serializer the serializer to set
     */
    public void setSerializer(OpenmrsSerializer serializer) {
    	this.serializer = serializer;
    }
	
	
    //****************
    // Instance methods
    //****************
    
	/** 
	 * @see SerializedDefinitionService#getSupportedDefinitionTypes()
	 */
    @SuppressWarnings("unchecked")
    @Authorized
	public List<Class<Definition>> getSupportedDefinitionTypes() {
		List<Class<Definition>> d = new ArrayList<Class<Definition>>();
		for (Class<? extends OpenmrsObject> c : dao.getSupportedTypes()) {
			if (Definition.class.isAssignableFrom(c)) {
				d.add((Class<Definition>)c);
			}
		}
		return d;
	}

	/**
     * @see SerializedDefinitionService#getDefinition(Class, Integer)
     */
    @Authorized
    public <T extends Definition> T getDefinition(Class<T> definitionType, Integer id) {
    	checkDomainPrivilege(definitionType, READ);
    	SerializedObject so = dao.getSerializedObject(id);
    	try {
    		return dao.convertSerializedObject(definitionType, so);
    	}
    	catch (Exception e) {
    		ExceptionUtil.rethrowAuthenticationException(e);
    		log.warn("Unable to deserialize Definition: " + so, e);
    		return null;
    	}
    }

	/**
     * @see SerializedDefinitionService#getDefinitionByUuid(Class, String)
     */
    @Authorized
    public <T extends Definition> T getDefinitionByUuid(Class<T> definitionType, String uuid) {
    	checkDomainPrivilege(definitionType, READ);
    	SerializedObject so = dao.getSerializedObjectByUuid(uuid);
    	try {
    		return dao.convertSerializedObject(definitionType, so);
    	}
    	catch (Exception e) {
    		ExceptionUtil.rethrowAuthenticationException(e);
    		log.warn("Unable to deserialize Definition : " + so, e);
    		return null;
    	}
    }

    /**
     * @see SerializedDefinitionService#getAllDefinitions(Class, boolean)
     */
    @Authorized
    public <T extends Definition> List<T> getAllDefinitions(Class<T> definitionType, boolean includeRetired) {
    	checkDomainPrivilege(definitionType, READ);
    	List<T> ret = new ArrayList<T>();
    	for (SerializedObject so : dao.getAllSerializedObjects(definitionType, includeRetired)) {
        	try {
        		ret.add(dao.convertSerializedObject(definitionType, so));
        	}
        	catch (Exception e) {
        		ExceptionUtil.rethrowAuthenticationException(e);
        		log.warn("Unable to deserialize Definition: " + so, e);
        	}
    	}
    	return ret;
    }
    
    /**
     * @see SerializedDefinitionService#getAllDefinitionSummaries(Class, boolean)
     */
    @Authorized
    public <T extends Definition> List<DefinitionSummary> getAllDefinitionSummaries(Class<T> definitionType,
                                                                                    boolean includeRetired) {
    	checkDomainPrivilege(definitionType, READ);
    	List<DefinitionSummary> ret = new ArrayList<DefinitionSummary>();
    	for (SerializedObject so : dao.getAllSerializedObjects(definitionType, includeRetired)) {
    		ret.add(new DefinitionSummary(so));
    	}
    	Collections.sort(ret, new Comparator<DefinitionSummary>() {
			public int compare(DefinitionSummary o1, DefinitionSummary o2) {
				return o1.getName().toUpperCase().compareTo(o2.getName().toUpperCase());
			}
    	});
    	return ret;
    }
    
    /**
     * @see SerializedDefinitionService#getInvalidDefinitions(boolean)
     */
    @Authorized
    public List<SerializedObject> getInvalidDefinitions(boolean includeRetired) {
    	List<SerializedObject> ret = new ArrayList<SerializedObject>();
    	for (Class<Definition> clazz : getSupportedDefinitionTypes()) {
    		ret.addAll(findInvalidDefinitions(clazz, includeRetired));
    	}
    	return ret;
    }
    
    /**
     * @see SerializedDefinitionService#getInvalidDefinitions(Class, boolean)
     */
    @Authorized
    public <T extends Definition> List<SerializedObject> getInvalidDefinitions(Class<T> definitionType, boolean includeRetired) {
    	checkDomainPrivilege(definitionType, READ);
    	return findInvalidDefinitions(definitionType, includeRetired);
    }

    private List<SerializedObject> findInvalidDefinitions(Class<? extends Definition> definitionType, boolean includeRetired) {
    	List<SerializedObject> ret = new ArrayList<SerializedObject>();
    	for (SerializedObject so : dao.getAllSerializedObjects(definitionType, includeRetired)) {
        	try {
        		dao.convertSerializedObject(definitionType, so);
        	}
        	catch (Exception e) {
        		ExceptionUtil.rethrowAuthenticationException(e);
        		ret.add(so);
        	}
    	}
    	return ret;
    }
    
    /**
     * @see SerializedDefinitionService#getNumberOfDefinitions(Class, boolean)
     */
    @Authorized
	public <T extends Definition> int getNumberOfDefinitions(Class<T> definitionType, boolean includeRetired) {
    	checkDomainPrivilege(definitionType, READ);
		return dao.getAllSerializedObjects(definitionType, includeRetired).size();
	}

	/**
     * @see SerializedDefinitionService#getDefinitions(Class, String, boolean)
     */
    @Authorized
	public <T extends Definition> List<T> getDefinitions(Class<T> definitionType, String name, boolean exactMatchOnly) {
    	checkDomainPrivilege(definitionType, READ);
    	List<T> ret = new ArrayList<T>();
    	for (SerializedObject so : dao.getAllSerializedObjectsByName(definitionType, name, exactMatchOnly)) {
        	try {
        		ret.add(dao.convertSerializedObject(definitionType, so));
        	}
        	catch (Exception e) {
        		ExceptionUtil.rethrowAuthenticationException(e);
        		log.warn("Unable to deserialize Definition: " + so, e);
        	}
    	}
    	return ret;
    }

	/**
	 * @see SerializedDefinitionService#saveDefinition(Definition)
	 */
    @Authorized
    public <T extends Definition> T saveDefinition(T definition) {
    	checkDomainPrivilege(definition.getClass(), SAVE);
    	checkTypeUnchanged(definition);
    	//TODO This setting of audit fields can be safely removed after TRUNK-3876 is fixed.
		//check if existing definition
		if (definition.getId() != null) {
			definition.setChangedBy(Context.getAuthenticatedUser());
			definition.setDateChanged(new Date());
    	}
		else {
			//new definition
			if (definition.getCreator() == null) {
				definition.setCreator(Context.getAuthenticatedUser());
			}
			if (definition.getDateCreated() == null) {
				definition.setDateCreated(new Date());
			}
		}
     	
    	return dao.saveObject(definition, serializer);
    }

    /**
     * @see SerializedDefinitionService#purgeDefinition(Definition)
     */
    @Authorized
    public <T extends Definition> void purgeDefinition(T definition) {
    	purge(dao.getSerializedObject(definition.getId()));
    }

	/**
	 * @see SerializedDefinitionService#purgeDefinition(String)
	 */
    @Authorized
	public void purgeDefinition(String uuid) {
		purge(dao.getSerializedObjectByUuid(uuid));
	}

    /**
     * Purges the stored row, whatever the caller claimed it was. Report definitions are handed to
     * ReportDefinitionService, which enforces its own privileges and also purges their report requests and designs.
     */
    private void purge(SerializedObject serializedDefinition) {
    	Class<?> type = typeOf(serializedDefinition);
    	if (type != null && ReportDefinition.class.isAssignableFrom(type)) {
    		Context.getService(ReportDefinitionService.class).purgeDefinition(serializedDefinition.getUuid());
    		return;
    	}
    	checkDomainPrivilege(type, PURGE);
    	dao.purgeObject(serializedDefinition.getId());
    }

	/** 
	 * @see SerializedDefinitionService#getSerializedDefinitionByUuid(String)
	 */
    @Authorized
	public SerializedObject getSerializedDefinitionByUuid(String uuid) {
		SerializedObject obj = dao.getSerializedObjectByUuid(uuid);
		if (obj != null) {
			checkDomainPrivilege(typeOf(obj), READ);
		}
		return obj;
	}

	/** 
	 * @see SerializedDefinitionService#saveSerializedDefinition(SerializedObject)
	 */
    @Authorized
	public void saveSerializedDefinition(SerializedObject serializedDefinition) {
		Definition d = dao.convertSerializedObject(Definition.class, serializedDefinition);
		checkDomainPrivilege(d.getClass(), SAVE);
		checkTypeUnchanged(d);
		dao.saveObject(d);
	}

    //****************
    // Domain privileges
    //****************

    /** The {@link DefinitionService} methods whose privileges this service's reads, saves and purges enforce. */
    private static final String READ = "getDefinitionByUuid";

    private static final String SAVE = "saveDefinition";

    private static final String PURGE = "purgeDefinition";

    /**
     * Saves overwrite the row with the definition's id, so a definition may not be saved over a row of another
     * type: the privilege checked for the definition's own type would not cover the definition it replaces.
     */
    private void checkTypeUnchanged(Definition definition) {
    	if (definition.getId() == null) {
    		return;
    	}
    	SerializedObject existing = dao.getSerializedObject(definition.getId());
    	Class<?> type = dao.getRegisteredTypeForObject(definition);
    	if (existing != null && (type == null || !type.getName().equals(existing.getType()))) {
    		throw new APIException("Cannot save a " + definition.getClass().getName() + " over the "
    		        + existing.getType() + " with id " + definition.getId());
    	}
    }

    /**
     * Enforces the privilege that the {@link DefinitionService} for {@code definitionType} declares on its
     * {@code operation} method, as the authorization advice would for a call to that method. A type with no
     * registered service, or one that cannot be resolved, requires Manage Report Definitions.
     */
    private void checkDomainPrivilege(Class<?> definitionType, String operation) {
    	Authorized authorized = domainAuthorization(definitionType, operation);
    	if (authorized == null) {
    		requirePrivileges(new String[] { ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS }, true);
    	}
    	else {
    		requirePrivileges(authorized.value(), authorized.requireAll());
    	}
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private Authorized domainAuthorization(Class<?> definitionType, String operation) {
    	if (definitionType == null || !Definition.class.isAssignableFrom(definitionType)) {
    		return null;
    	}
    	DefinitionService<?> service;
    	try {
    		service = DefinitionContext.getDefinitionService((Class) definitionType);
    	}
    	catch (IllegalArgumentException e) {
    		return null;
    	}
    	// the registered service is a proxy; the annotations the advice enforces are on its most specific
    	// DefinitionService interface, including the ones javac copies onto the bridges for generic methods
    	Class<?> serviceInterface = null;
    	for (Class<?> candidate : ClassUtils.getAllInterfacesForClass(service.getClass())) {
    		if (DefinitionService.class.isAssignableFrom(candidate)
    		        && (serviceInterface == null || serviceInterface.isAssignableFrom(candidate))) {
    			serviceInterface = candidate;
    		}
    	}
    	try {
    		Method method = READ.equals(operation) ? serviceInterface.getMethod(operation, String.class)
    		        : serviceInterface.getMethod(operation, Definition.class);
    		return method.getAnnotation(Authorized.class);
    	}
    	catch (NoSuchMethodException e) {
    		return null;
    	}
    }

    /** Mirrors core's AuthorizationAdvice: no privileges means any authenticated user. */
    private void requirePrivileges(String[] privileges, boolean requireAll) {
    	if (privileges.length == 0) {
    		if (!Context.isAuthenticated()) {
    			throw new APIAuthenticationException("Authentication required");
    		}
    		return;
    	}
    	for (String privilege : privileges) {
    		boolean held = Context.hasPrivilege(privilege);
    		if (held && !requireAll) {
    			return;
    		}
    		if (!held && requireAll) {
    			throw new APIAuthenticationException("Privileges required: " + Arrays.toString(privileges));
    		}
    	}
    	if (!requireAll) {
    		throw new APIAuthenticationException("Privileges required: " + Arrays.toString(privileges));
    	}
    }

    private Class<?> typeOf(SerializedObject serializedObject) {
    	try {
    		return Context.loadClass(serializedObject.getType());
    	}
    	catch (ClassNotFoundException e) {
    		return null;
    	}
    }
}
