package se.storgatan.schema;

import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.navigation.NavController;
import androidx.navigation.NavOptions;
import androidx.navigation.fragment.NavHostFragment;
import androidx.navigation.ui.NavigationUI;

import com.google.android.material.badge.BadgeDrawable;
import com.google.android.material.bottomnavigation.BottomNavigationView;

import javax.inject.Inject;

import dagger.hilt.android.AndroidEntryPoint;
import se.storgatan.schema.data.session.SessionState;
import se.storgatan.schema.data.session.SessionStore;
import se.storgatan.schema.domain.ShiftRepository;

@AndroidEntryPoint
public class MainActivity extends AppCompatActivity {

    @Inject
    SessionStore sessionStore;
    @Inject
    ShiftRepository shiftRepository;

    private BottomNavigationView bottomNav;
    private NavController navController;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        bottomNav = findViewById(R.id.bottom_nav);
        NavHostFragment navHostFragment =
                (NavHostFragment) getSupportFragmentManager().findFragmentById(R.id.nav_host_fragment);
        navController = navHostFragment.getNavController();

        NavigationUI.setupWithNavController(bottomNav, navController);

        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            NavOptions options = new NavOptions.Builder()
                    .setPopUpTo(navController.getGraph().getStartDestinationId(), false, true)
                    .setLaunchSingleTop(true)
                    .setRestoreState(true)
                    .build();
            navController.navigate(id, null, options);
            return true;
        });

        navController.addOnDestinationChangedListener((controller, dest, args) -> {
            int id = dest.getId();
            boolean showBar = id == R.id.myShiftsFragment
                    || id == R.id.calendarFragment
                    || id == R.id.availableShiftsFragment
                    || id == R.id.notificationsFragment;
            bottomNav.setVisibility(showBar ? View.VISIBLE : View.GONE);
        });

        sessionStore.getState().observe(this, state -> {
            if (state instanceof SessionState.LoggedIn) {
                if (navController.getCurrentDestination() != null
                        && navController.getCurrentDestination().getId() == R.id.loginFragment) {
                    navController.navigate(R.id.action_login_to_myShifts);
                }
            } else if (state instanceof SessionState.LoggedOut
                    && navController.getCurrentDestination() != null
                    && navController.getCurrentDestination().getId() != R.id.loginFragment) {
                navController.navigate(R.id.loginFragment, null,
                        new NavOptions.Builder()
                                .setPopUpTo(navController.getGraph().getId(), true)
                                .build());
            }
        });

        shiftRepository.getUnreadCount().observe(this, count -> {
            BadgeDrawable badge = bottomNav.getOrCreateBadge(R.id.notificationsFragment);
            if (count != null && count > 0) {
                badge.setVisible(true);
                badge.setNumber(count);
            } else {
                badge.setVisible(false);
                badge.clearNumber();
            }
        });
    }
}
