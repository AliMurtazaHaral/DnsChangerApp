package com.dns.dnschangerapp.presentation.fragments;

import androidx.annotation.CheckResult;
import androidx.annotation.NonNull;
import androidx.navigation.ActionOnlyNavDirections;
import androidx.navigation.NavDirections;
import com.dns.dnschangerapp.R;

public class HomeFragmentDirections {
  private HomeFragmentDirections() {
  }

  @CheckResult
  @NonNull
  public static NavDirections actionHomeFragmentToSettingsFragment() {
    return new ActionOnlyNavDirections(R.id.action_homeFragment_to_settingsFragment);
  }

  @CheckResult
  @NonNull
  public static NavDirections actionHomeFragmentToChangeDnsFragment() {
    return new ActionOnlyNavDirections(R.id.action_homeFragment_to_changeDnsFragment);
  }
}
