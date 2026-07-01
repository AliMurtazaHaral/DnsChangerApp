package com.dns.dnschangerapp.presentation.fragments;

import androidx.annotation.CheckResult;
import androidx.annotation.NonNull;
import androidx.navigation.ActionOnlyNavDirections;
import androidx.navigation.NavDirections;
import com.dns.dnschangerapp.R;

public class SplashFragmentDirections {
  private SplashFragmentDirections() {
  }

  @CheckResult
  @NonNull
  public static NavDirections actionSplashFragmentToHomeFragment() {
    return new ActionOnlyNavDirections(R.id.action_splashFragment_to_homeFragment);
  }
}
