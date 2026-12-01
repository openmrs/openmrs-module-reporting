/**
 * This Source Code Form is subject to the terms of the Mozilla Public License,
 * v. 2.0. If a copy of the MPL was not distributed with this file, You can
 * obtain one at http://mozilla.org/MPL/2.0/. OpenMRS is also distributed under
 * the terms of the Healthcare Disclaimer located at http://openmrs.org/license.
 *
 * Copyright (C) OpenMRS Inc. OpenMRS is a registered trademark and the OpenMRS
 * graphic logo is a trademark of OpenMRS Inc.
 */
package org.openmrs.module.reporting.common;

import org.openmrs.util.OpenmrsUtil;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Date;

/**
 * Represents an Age as of a certain date
 */
public class Age {

	/**
	 * Units that the age can be returned in
	 */
	public enum Unit {
		YEARS, MONTHS
	}

	//***********************
	// PROPERTIES
	//***********************

	private Date birthDate;
	private Date currentDate;

	//***********************
	// CONSTRUCTORS
	//***********************

	/**
	 * Full Constructor
	 */
	public Age(Date birthDate) {
		this(birthDate, new Date());
	}

	/**
	 * Full Constructor
	 */
	public Age(Date birthDate, Date currentDate) {
		setBirthDate(birthDate);
		setCurrentDate(currentDate);
	}

	//***********************
	// INSTANCE METHODS
	//***********************

	/**
	 * Return the age in full years
	 */
	public Integer getFullYears() {
		if (birthDate != null) {
			return (int) fullUnitsBetween(toLocalDate(birthDate), toLocalDate(currentDate), ChronoUnit.YEARS);
		}
		return null;
	}

	/**
	 * Return the age in full months
	 */
	public Integer getFullMonths() {
		if (birthDate != null) {
			return (int) fullUnitsBetween(toLocalDate(birthDate), toLocalDate(currentDate), ChronoUnit.MONTHS);
		}
		return null;
	}

	/**
	 * Return the age in full months since last birthday
	 */
	public Integer getFullMonthsSinceLastBirthday() {
		if (birthDate != null) {
			int fullMonths = getFullMonths();
			return fullMonths % 12;
		}
		return null;
	}

	/**
	 * Counts the whole years or months from {@code start} to {@code end}, treating a unit as complete once
	 * adding it to {@code start} does not pass {@code end}. Adding a unit clamps to the end of a shorter month,
	 * so someone born on 29 February has a full year on 28 February of a non-leap year, and 31 January to
	 * 29 February is a full month. ChronoUnit alone would require the day of month itself to be reached;
	 * this keeps ages identical to those calculated by earlier versions of this module.
	 */
	private static long fullUnitsBetween(LocalDate start, LocalDate end, ChronoUnit unit) {
		if (end.isBefore(start)) {
			return -fullUnitsBetween(end, start, unit);
		}
		long units = unit.between(start, end);
		while (!start.plus(units + 1, unit).isAfter(end)) {
			units++;
		}
		return units;
	}

	private static LocalDate toLocalDate(Date date) {
		return Instant.ofEpochMilli(date.getTime()).atZone(ZoneId.systemDefault()).toLocalDate();
	}

	@Override
	public boolean equals(Object o) {
		if (o == null || !(o instanceof Age)) {
			return false;
		}
		Age other = (Age) o;
		return OpenmrsUtil.nullSafeEquals(getBirthDate(), other.getBirthDate()) && OpenmrsUtil.nullSafeEquals(getCurrentDate(), other.getCurrentDate());
	}

	@Override
	public int hashCode() {
		return (getBirthDate() != null ? getBirthDate().hashCode() : 0) + (getCurrentDate() != null ? getCurrentDate().hashCode() : 0);
	}

	/**
	 * @see Object#toString()
	 */
	public String toString() {
		return ObjectUtil.nvlStr(getFullYears(), "");
	}

	//***********************
	// PROPERTY ACCESS
	//***********************

	/**
	 * @return the birthDate
	 */
	public Date getBirthDate() {
		return new Date(birthDate.getTime());
	}

	/**
	 * @param birthDate the birthDate to set; null is taken to mean now
	 */
	public void setBirthDate(Date birthDate) {
		this.birthDate = birthDate == null ? new Date() : new Date(birthDate.getTime());
	}

	/**
	 * @return the currentDate
	 */
	public Date getCurrentDate() {
		return new Date(currentDate.getTime());
	}

	/**
	 * @param currentDate the currentDate to set; null is taken to mean now
	 */
	public void setCurrentDate(Date currentDate) {
		this.currentDate = currentDate == null ? new Date() : new Date(currentDate.getTime());
	}
}
