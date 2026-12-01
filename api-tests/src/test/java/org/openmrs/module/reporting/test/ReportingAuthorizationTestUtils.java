/**
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.reporting.test;

import org.openmrs.Person;
import org.openmrs.PersonName;
import org.openmrs.Privilege;
import org.openmrs.Role;
import org.openmrs.User;
import org.openmrs.annotation.Authorized;
import org.openmrs.api.APIAuthenticationException;
import org.openmrs.api.UserService;
import org.openmrs.api.context.Context;
import org.openmrs.module.reporting.ReportingConstants;
import org.openmrs.util.PrivilegeConstants;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

/**
 * Machinery shared by the *AuthorizationTest classes, which verify that the {@link Authorized}
 * annotations on this module's services are actually enforced by the OpenMRS authorization advice.
 * <p/>
 * Those tests cannot use the user that {@code BaseModuleContextSensitiveTest} authenticates by default,
 * because it is a superuser and would bypass every check. Instead each test authenticates as a
 * purpose-built user holding only the privileges the test asks for, plus every core OpenMRS privilege
 * that is not itself under test. Granting the core privileges keeps the tests focused: without them,
 * calls would fail with an unrelated {@link APIAuthenticationException} (for example when the serializer
 * loads the creator of a definition, which needs "Get Users").
 * <p/>
 * This is a utility rather than a superclass so that the tests remain plain
 * {@code BaseModuleContextSensitiveTest}s and can live in the package of the service they cover. All state
 * it keeps is per-thread, mirroring the {@link Context}'s own user context.
 */
public class ReportingAuthorizationTestUtils {

	/**
	 * Every privilege this module declares in its config.xml, plus the two core privileges its services
	 * name, "View Reports" for viewing reports and "Delete Reports" for purges. These are the privileges the
	 * annotations under test can require, so they are withheld from the test user unless a test asks for
	 * them.
	 */
	public static final Set<String> REPORTING_PRIVILEGES = Collections.unmodifiableSet(new HashSet<String>(Arrays.asList(
	    ReportingConstants.PRIV_MANAGE_REPORTS, ReportingConstants.PRIV_MANAGE_REPORT_DEFINITIONS,
	    ReportingConstants.PRIV_MANAGE_DATA_SET_DEFINITIONS, ReportingConstants.PRIV_MANAGE_INDICATOR_DEFINITIONS,
	    ReportingConstants.PRIV_MANAGE_DIMENSION_DEFINITIONS, ReportingConstants.PRIV_MANAGE_COHORT_DEFINITIONS,
	    ReportingConstants.PRIV_MANAGE_REPORT_DESIGNS, ReportingConstants.PRIV_MANAGE_SCHEDULED_REPORT_TASKS,
	    ReportingConstants.PRIV_RUN_REPORTS, ReportingConstants.PRIV_VIEW_REPORTS,
	    ReportingConstants.PRIV_DELETE_REPORTS)));

	/** Tracks the proxy privileges added for the running test so that they can all be dropped again. */
	private static final ThreadLocal<List<String>> PROXY_PRIVILEGES = new ThreadLocal<List<String>>() {

		@Override
		protected List<String> initialValue() {
			return new ArrayList<String>();
		}
	};

	/** Static so that repeated calls within one test still produce unique role and user names. */
	private static int userCount = 0;

	private ReportingAuthorizationTestUtils() {
	}

	/**
	 * Authenticates as a user holding exactly the passed reporting privileges. Every other privilege named
	 * in {@link #REPORTING_PRIVILEGES} is withheld.
	 */
	public static void authenticateWith(String... granted) {
		authenticateWithheld(REPORTING_PRIVILEGES, granted);
	}

	/**
	 * As {@link #authenticateWith(String...)}, but for services guarded by a core privilege such as
	 * "Get Patients": anything under test has to be named here so that it is not handed to the user as one
	 * of the blanket core privileges.
	 *
	 * @param withheld the privileges the test user must not hold unless explicitly granted
	 * @param granted the privileges the test user should hold
	 */
	public static void authenticateWithheld(Set<String> withheld, String... granted) {
		UserService userService = Context.getUserService();

		String suffix = "AuthorizationTest" + (++userCount);
		Role role = new Role("Role " + suffix, "Role for " + suffix);
		for (String privilegeName : granted) {
			Privilege privilege = userService.getPrivilege(privilegeName);
			if (privilege == null) {
				privilege = userService.savePrivilege(new Privilege(privilegeName, privilegeName));
			}
			role.addPrivilege(privilege);
		}
		userService.saveRole(role);

		Person person = new Person();
		person.setGender("F");
		person.addName(new PersonName("Test", null, suffix));

		User user = new User(person);
		user.setUsername("user" + suffix);
		user.addRole(role);

		String password = "Test1234";
		userService.createUser(user, password);
		Context.flushSession();

		Context.logout();
		Context.authenticate(user.getUsername(), password);
		assertEquals(user.getUsername(), Context.getAuthenticatedUser().getUsername());
		grantCoreOpenmrsPrivileges(withheld);

		// Pin down exactly which privileges the user has. Without this the negative tests could pass for
		// the wrong reason - an APIAuthenticationException raised by some unrelated check.
		Set<String> grantedSet = new HashSet<String>(Arrays.asList(granted));
		for (String privilegeName : grantedSet) {
			assertTrue("test user should hold " + privilegeName, Context.hasPrivilege(privilegeName));
		}
		for (String privilegeName : withheld) {
			if (!grantedSet.contains(privilegeName)) {
				assertFalse("test user should not hold " + privilegeName, Context.hasPrivilege(privilegeName));
			}
		}
	}

	/**
	 * Grants the authenticated user every privilege core declares in {@link PrivilegeConstants}, other than
	 * the ones under test, so that the tests only ever fail on a privilege under test. Without this, calls
	 * fail on unrelated core checks - for example the serializer looks up the creator of a definition,
	 * which needs "Get Users".
	 * <p/>
	 * These are granted as proxy privileges rather than as real role privileges because the in-memory test
	 * database contains very few privilege rows, and creating a couple of hundred of them per test is
	 * prohibitively slow.
	 */
	private static void grantCoreOpenmrsPrivileges(Set<String> withheld) {
		for (Field field : PrivilegeConstants.class.getDeclaredFields()) {
			if (!Modifier.isStatic(field.getModifiers()) || !String.class.equals(field.getType())) {
				continue;
			}
			try {
				String value = (String) field.get(null);
				// PrivilegeConstants also holds a couple of string constants that are not privileges
				if (value != null && !value.contains(".") && !withheld.contains(value)) {
					Context.addProxyPrivilege(value);
					PROXY_PRIVILEGES.get().add(value);
				}
			}
			catch (IllegalAccessException e) {
				throw new IllegalStateException("Unable to read " + field.getName(), e);
			}
		}
	}

	/**
	 * Drops the proxy privileges granted above and the restricted user, so that the next test does not
	 * inherit either. Call this from an {@code @After} method.
	 * <p/>
	 * Deliberately no re-authentication here: the framework's own setup authenticates before every test, on
	 * a fresh transaction. Doing it here instead runs against the finished test's session, where
	 * deserializing a definition has left a modified User attached, so authenticating as admin fails - and
	 * the inherited {@code authenticate()} reacts to that failure by prompting for credentials on stdin,
	 * which would hang the build.
	 */
	public static void resetAuthorization() {
		List<String> proxyPrivileges = PROXY_PRIVILEGES.get();
		for (String privilege : proxyPrivileges) {
			Context.removeProxyPrivilege(privilege);
		}
		proxyPrivileges.clear();
		Context.logout();
	}

	/**
	 * Runs the passed call as the currently authenticated user and asserts that the authorization advice
	 * rejects it on the called method's own annotation. The advice runs on the proxy, before the method
	 * body, so a correctly rejected call raises {@link APIAuthenticationException} without any of this
	 * module's main code on the stack. A rejection raised from inside an implementation came from some inner
	 * call's annotation instead, and would let the test pass even if the annotation under test were removed.
	 */
	public static void assertNotAuthorized(Invocation invocation) {
		assertNotAuthorizedBy(null, invocation);
	}

	/**
	 * As {@link #assertNotAuthorized}, for a service implementation that checks privileges itself rather
	 * than through its annotations: the rejection must come from {@code checkingClass}, and from no other
	 * main code it calls.
	 */
	public static void assertNotAuthorizedBy(Class<?> checkingClass, Invocation invocation) {
		try {
			invocation.run();
			fail("Expected an APIAuthenticationException for user " + Context.getAuthenticatedUser().getUsername());
		}
		catch (APIAuthenticationException e) {
			for (StackTraceElement frame : e.getStackTrace()) {
				boolean checker = checkingClass != null && frame.getClassName().equals(checkingClass.getName());
				if (!checker && isModuleMainCode(frame.getClassName())) {
					throw new AssertionError("Expected the called method's own annotation to reject the call, but it "
					        + "was rejected by an inner call made from " + frame, e);
				}
			}
		}
		catch (Exception e) {
			throw new AssertionError("Expected an APIAuthenticationException but the call failed with " + e, e);
		}
	}

	/** Test classes share the module's packages, so they are told apart by name. */
	private static boolean isModuleMainCode(String className) {
		return className.startsWith("org.openmrs.module.reporting.") && !className.contains("Test");
	}

	/**
	 * A {@link Runnable} that may throw, so that tests can pass service calls declaring checked exceptions
	 * (such as the definition services' evaluate methods) straight to {@link #assertNotAuthorized}.
	 */
	public interface Invocation {

		void run() throws Exception;
	}

	/** Convenience for building the withheld set of a service guarded by core privileges. */
	public static Set<String> reportingPrivilegesPlus(String... additional) {
		Set<String> withheld = new HashSet<String>(REPORTING_PRIVILEGES);
		withheld.addAll(Arrays.asList(additional));
		return withheld;
	}
}
