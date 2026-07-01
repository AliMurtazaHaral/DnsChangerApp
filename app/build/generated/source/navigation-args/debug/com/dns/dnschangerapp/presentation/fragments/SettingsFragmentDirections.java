package com.dns.dnschangerapp.presentation.fragments;

import androidx.annotation.CheckResult;
import androidx.annotation.NonNull;
import androidx.navigation.ActionOnlyNavDirections;
import androidx.navigation.NavDirections;
import com.dns.dnschangerapp.R;

public class SettingsFragmentDirections {
  private SettingsFragmentDirections() {
  }

  @CheckResult
  @NonNull
  public static NavDirections actionSettingsFragmentToAboutUsFragment() {
    return new ActionOnlyNavDirections(R.id.action_settingsFragment_to_aboutUsFragment);
  }

  @CheckResult
  @NonNull
  public static NavDirections actionSettingsFragmentToPrivacyFragment() {
    return new ActionOnlyNavDirections(R.id.action_settingsFragment_to_privacyFragment);
  }

  @CheckResult
  @NonNull
  public static NavDirections actionSettingsFragmentToTermsFragment() {
    return new ActionOnlyNavDirections(R.id.action_settingsFragment_to_termsFragment);
  }
}
