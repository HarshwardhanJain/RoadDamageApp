package com.example.roaddamageapp.util

import javax.inject.Inject
import javax.inject.Singleton

/** Holds the currently logged-in user's info in memory after login. */
@Singleton
class UserSession @Inject constructor() {
    var userId: String = "local"
    var userName: String = ""
    var userFirstName: String = ""
    var userLastName: String = ""
    var userPhone: String = ""
    var userEmail: String = ""
    var userRole: String = "citizen"
}
