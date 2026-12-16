package com.satisebika.hardware.core.commerce

import kotlinx.coroutines.flow.Flow

/*
 * Extension points for a future online-ordering phase. INTERFACES ONLY:
 * nothing in the app implements or binds them, and no screen uses them.
 * Turning any of this on is a new feature that needs the owner's approval.
 */

data class CartLine(val productId: String, val variantId: String?, val quantity: Int)

interface CartRepository {
    fun observeCart(): Flow<List<CartLine>>
    suspend fun add(line: CartLine)
    suspend fun remove(productId: String, variantId: String?)
    suspend fun clear()
}

enum class OrderStatus { PLACED, CONFIRMED, PACKED, OUT_FOR_DELIVERY, DELIVERED, CANCELLED }

data class Order(val id: String, val lines: List<CartLine>, val status: OrderStatus, val total: Double?)

interface OrderRepository {
    fun observeOrders(): Flow<List<Order>>
    suspend fun place(lines: List<CartLine>): Result<Order>
    suspend fun cancel(orderId: String): Result<Unit>
}

sealed interface PaymentResult {
    data class Success(val reference: String) : PaymentResult
    data class Failed(val reason: String) : PaymentResult
    data object Cancelled : PaymentResult
}

interface PaymentGateway {
    suspend fun pay(orderId: String, amount: Double, currency: String = "INR"): PaymentResult
}

data class CustomerProfile(val id: String, val name: String?, val phone: String?)

interface CustomerAccount {
    fun observeProfile(): Flow<CustomerProfile?>
    suspend fun signOut()
}

data class DeliveryUpdate(val orderId: String, val status: OrderStatus, val note: String?)

interface DeliveryTracking {
    fun observe(orderId: String): Flow<DeliveryUpdate>
}

interface CouponEngine {
    /** Returns the discount amount, or null when the code doesn't apply. */
    suspend fun evaluate(code: String, lines: List<CartLine>): Double?
}

data class Review(val productId: String, val rating: Int, val text: String?)

interface ReviewService {
    fun observeReviews(productId: String): Flow<List<Review>>
    suspend fun submit(review: Review): Result<Unit>
}

data class ChatMessage(val id: String, val fromCustomer: Boolean, val text: String, val sentAtEpochMillis: Long)

interface ChatService {
    fun observeMessages(): Flow<List<ChatMessage>>
    suspend fun send(text: String): Result<Unit>
}
